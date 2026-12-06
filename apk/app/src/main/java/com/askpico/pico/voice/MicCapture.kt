package com.askpico.pico.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Own mic capture for the injection pipeline. The audio source is VOICE_COMMUNICATION:
 * that is the capture path phones tune for calls, with hardware/DSP noise suppression,
 * acoustic echo cancellation and automatic gain control where the device provides them.
 * VOICE_RECOGNITION deliberately gets none of that (the Android compatibility rules even
 * forbid noise reduction on it), which is a large part of why the plain recognizer
 * struggles with background noise.
 *
 * Captured PCM is handed out in small chunks through a bounded queue; when the queue
 * overflows the oldest audio is dropped, because a recognizer falling behind needs the
 * freshest sound, not a growing lag.
 */
class MicCapture {
    data class Chunk(val data: ByteArray, val length: Int)

    private val queue = ArrayBlockingQueue<Chunk>(64)
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    private var record: AudioRecord? = null
    private var suppressor: android.media.audiofx.NoiseSuppressor? = null
    private var echoCanceler: android.media.audiofx.AcousticEchoCanceler? = null

    /** Latest RMS energy of captured audio, for diagnostics and the listening glow. */
    @Volatile var lastRms: Float = 0f
        private set

    @Volatile var activeSource: Int = MediaRecorder.AudioSource.VOICE_COMMUNICATION
        private set

    val isRunning: Boolean get() = running.get()

    @SuppressLint("MissingPermission") // mic permission is granted before hold starts
    fun start() {
        if (running.get()) return
        queue.clear()
        running.set(true)
        val worker = Thread({
            val rec = openRecord() ?: run {
                Log.w(TAG, "no audio source could be opened")
                running.set(false)
                return@Thread
            }
            record = rec
            val buffer = ByteArray(FRAME_BYTES)
            try {
                rec.startRecording()
                Log.i(TAG, "capture started source=${sourceName(activeSource)} rate=$SAMPLE_RATE")
                while (running.get()) {
                    val read = rec.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        lastRms = rms(buffer, read)
                        val copy = buffer.copyOf(read)
                        if (!queue.offer(Chunk(copy, read))) {
                            queue.poll() // drop the oldest chunk; freshness beats completeness
                            queue.offer(Chunk(copy, read))
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "capture loop ended: ${t.javaClass.simpleName}")
            } finally {
                releaseEffects()
                runCatching { rec.stop() }
                runCatching { rec.release() }
                record = null
                Log.i(TAG, "capture stopped")
            }
        }, "pico-mic")
        thread = worker
        worker.start()
    }

    private fun openRecord(): AudioRecord? {
        // VOICE_COMMUNICATION first for the DSP effects; plain MIC as the always-works fallback.
        for (source in listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)) {
            val min = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val rec = runCatching {
                AudioRecord.Builder()
                    .setAudioSource(source)
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(maxOf(min * 2, FRAME_BYTES * 4))
                    .build()
            }.getOrNull()
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) {
                activeSource = source
                logEffects(rec.audioSessionId)
                return rec
            }
            runCatching { rec?.release() }
        }
        return null
    }

    private fun logEffects(sessionId: Int) {
        // Whether the device offers noise suppression / echo cancellation for manual attach.
        // Even when VOICE_COMMUNICATION does not auto-apply them, the effects can attach to
        // the capture session directly on devices that implement them.
        runCatching {
            if (android.media.audiofx.NoiseSuppressor.isAvailable()) {
                suppressor = android.media.audiofx.NoiseSuppressor.create(sessionId)
                suppressor?.enabled = true
                Log.i(TAG, "noiseSuppressor attached enabled=${suppressor?.enabled}")
            } else {
                Log.i(TAG, "noiseSuppressor not available on this device")
            }
        }.onFailure { Log.w(TAG, "noiseSuppressor attach failed") }
        runCatching {
            if (android.media.audiofx.AcousticEchoCanceler.isAvailable()) {
                echoCanceler = android.media.audiofx.AcousticEchoCanceler.create(sessionId)
                echoCanceler?.enabled = true
                Log.i(TAG, "echoCanceler attached enabled=${echoCanceler?.enabled}")
            } else {
                Log.i(TAG, "echoCanceler not available on this device")
            }
        }.onFailure { Log.w(TAG, "echoCanceler attach failed") }
    }

    private fun releaseEffects() {
        runCatching { suppressor?.release() }
        runCatching { echoCanceler?.release() }
        suppressor = null
        echoCanceler = null
    }

    /** Next captured chunk, or null when the queue is empty for `timeoutMs`. */
    fun poll(timeoutMs: Long): Chunk? =
        runCatching { queue.poll(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull()

    fun stop() {
        running.set(false)
        thread?.interrupt()
        thread = null
    }

    private fun rms(buffer: ByteArray, length: Int): Float {
        var sum = 0.0
        var i = 0
        while (i + 1 < length) {
            val sample = (buffer[i].toInt() and 0xff) or (buffer[i + 1].toInt() shl 8)
            val s = sample.toShort().toInt()
            sum += s * s.toDouble()
            i += 2
        }
        return kotlin.math.sqrt(sum / (length / 2.0)).toFloat()
    }

    private fun sourceName(source: Int): String = when (source) {
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "voice_communication"
        MediaRecorder.AudioSource.MIC -> "mic"
        else -> "source_$source"
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val FRAME_BYTES = 1280 // 40 ms of 16 kHz mono PCM16 — small enough for low latency
        private const val TAG = "PicoMic"
    }
}
