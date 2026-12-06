package com.askpico.pico.voice

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.io.File

/**
 * One-time device capability probe for the injection pipeline. EXTRA_AUDIO_SOURCE is
 * optional for recognizer implementations, and when it is ignored the recognizer silently
 * opens the mic instead — the worst kind of failure, because everything looks fine.
 * The only definitive test is end-to-end: synthesize a known phrase to a file, stream it
 * through the pipe in a quiet moment, and check the transcript for the phrase. If the
 * words come back, the audio could only have arrived through the pipe.
 *
 * Result is cached in shared prefs: "works" / "failed" / absent while unknown.
 */
class InjectionSelfTest(private val context: Context) {
    enum class Result { UNKNOWN, WORKS, FAILED }

    fun cachedResult(): Result = when (prefs().getString(KEY, null)) {
        "works" -> Result.WORKS
        "failed" -> Result.FAILED
        else -> Result.UNKNOWN
    }

    /** Full probe: synthesize, stream, recognize, compare. Runs async; callback on main. */
    fun run(onDone: (Result) -> Unit) {
        val handler = Handler(Looper.getMainLooper())
        val wav = File(context.cacheDir, "injection-probe.wav")
        var tts: TextToSpeech? = null
        var finished = false

        fun finish(result: Result) {
            if (finished) return
            finished = true
            prefs().edit().putString(KEY, if (result == Result.WORKS) "works" else "failed").apply()
            Log.i(TAG, "self-test result=$result")
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            handler.post { onDone(result) }
        }

        // Never leave the probe hanging: 12 s ceiling for the whole thing.
        handler.postDelayed({
            Log.w(TAG, "self-test timeout")
            finish(Result.FAILED)
        }, 12_000)

        tts = TextToSpeech(context) { status ->
            if (status != TextToSpeech.SUCCESS) {
                Log.w(TAG, "self-test tts init failed")
                finish(Result.FAILED)
                return@TextToSpeech
            }
            val engine = tts
            if (engine == null) {
                finish(Result.FAILED)
            } else {
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onError(id: String?) {
                        Log.w(TAG, "self-test synthesis error")
                        finish(Result.FAILED)
                    }
                    override fun onDone(id: String?) {
                        streamProbe(wav) { transcript ->
                            val heard = transcript?.lowercase().orEmpty()
                            val hit = heard.contains("injection") || heard.contains("testing") || heard.contains("pico")
                            Log.i(TAG, "self-test transcript empty=${transcript.isNullOrBlank()} hit=$hit")
                            finish(if (hit) Result.WORKS else Result.FAILED)
                        }
                    }
                })
                val params = Bundle()
                @Suppress("DEPRECATION")
                val rc = engine.synthesizeToFile(PHRASE, params, wav, "injection-probe")
                if (rc != TextToSpeech.SUCCESS) {
                    Log.w(TAG, "self-test synthesis start failed")
                    finish(Result.FAILED)
                }
            }
        }
    }

    /** Streams the wav into a fresh recognizer through the injection pipe and reports the transcript. */
    private fun streamProbe(wav: File, onTranscript: (String?) -> Unit) {
        val bytes = wav.readBytes()
        val wavInfo = parseWav(bytes)
        if (wavInfo == null) {
            Log.w(TAG, "self-test wav parse failed size=${bytes.size}")
            onTranscript(null)
            return
        }
        Log.i(TAG, "self-test wav rate=${wavInfo.sampleRate} channels=${wavInfo.channels} pcmBytes=${bytes.size - wavInfo.dataOffset}")
        // Recognizer implementations are only guaranteed to understand 16 kHz mono; anything
        // else is resampled here with plain linear interpolation. This is a probe — artifacts
        // do not matter, the keywords survive.
        val pcm16 = if (wavInfo.sampleRate != 16000 || wavInfo.channels != 1) {
            resampleTo16kMono(bytes, wavInfo)
        } else {
            bytes.copyOfRange(wavInfo.dataOffset, bytes.size)
        }
        // Try the Google app's network recognition service explicitly: the default on-device
        // service (GoogleTTS) accepts the session but never delivers a single callback when
        // given injected audio, while the network service is the one English recognition
        // actually uses in the classic path.
        val component = android.content.ComponentName(
            "com.google.android.googlequicksearchbox",
            "com.google.android.voicesearch.serviceapi.GoogleRecognitionService",
        )
        val explicit = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context, component)
        }.getOrNull()
        Log.i(TAG, "self-test explicit recognizer ${if (explicit != null) "created" else "FAILED, falling back"}")
        val recognizer = explicit ?: SpeechRecognizer.createSpeechRecognizer(context)
        val pipe = runCatching { ParcelFileDescriptor.createPipe() }.getOrNull()
        if (pipe == null) {
            runCatching { recognizer.destroy() }
            onTranscript(null)
            return
        }
        var reported = false
        fun report(text: String?) {
            if (reported) return
            reported = true
            runCatching { recognizer.destroy() }
            runCatching { pipe[0].close() }
            onTranscript(text)
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                Log.i(TAG, "self-test ready")
            }
            override fun onBeginningOfSpeech() {
                Log.i(TAG, "self-test beginningOfSpeech")
            }
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) {
                Log.i(TAG, "self-test bufferReceived len=${buffer?.size}")
            }
            override fun onEndOfSpeech() {
                Log.i(TAG, "self-test endOfSpeech")
            }
            override fun onError(error: Int) {
                Log.w(TAG, "self-test recognizer error=$error")
                report(null)
            }
            override fun onResults(results: Bundle?) {
                report(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                Log.i(TAG, "self-test partial len=${text?.length}")
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0])
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        Log.i(TAG, "self-test starting explicit-component probe")
        recognizer.startListening(intent)

        Thread {
            try {
                val out = ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])
                var pos = 0
                while (pos < pcm16.size) {
                    val n = minOf(1280, pcm16.size - pos)
                    out.write(pcm16, pos, n)
                    out.flush()
                    pos += n
                    Thread.sleep(20) // roughly realtime pacing, like a live mic
                }
                out.close() // EOF finalizes the probe session
            } catch (t: Throwable) {
                Log.w(TAG, "self-test stream ended: ${t.javaClass.simpleName}")
            }
        }.start()
    }

    /** Naive linear-interpolation resampler to 16 kHz mono 16-bit PCM. Probe-grade, not hifi. */
    private fun resampleTo16kMono(wav: ByteArray, info: WavInfo): ByteArray {
        val frames = (wav.size - info.dataOffset) / 2 / info.channels
        val outFrames = (frames.toLong() * 16000 / info.sampleRate).toInt()
        val out = ByteArray(outFrames * 2)
        fun sampleAt(frame: Int, channel: Int): Int {
            val pos = info.dataOffset + (frame * info.channels + channel) * 2
            if (pos + 1 >= wav.size) return 0
            return (wav[pos].toInt() and 0xff) or (wav[pos + 1].toInt() shl 8)
        }
        for (i in 0 until outFrames) {
            val srcPos = i.toDouble() * info.sampleRate / 16000
            val f0 = srcPos.toInt()
            val frac = srcPos - f0
            val s0 = sampleAt(f0, 0).toShort().toInt()
            val s1 = sampleAt(f0 + 1, 0).toShort().toInt()
            val v = (s0 + (s1 - s0) * frac).toInt().coerceIn(-32768, 32767)
            out[i * 2] = (v and 0xff).toByte()
            out[i * 2 + 1] = ((v shr 8) and 0xff).toByte()
        }
        return out
    }

    private data class WavInfo(val sampleRate: Int, val channels: Int, val dataOffset: Int)

    /** Minimal PCM wav parse: walks chunks instead of assuming a fixed 44-byte header. */
    private fun parseWav(bytes: ByteArray): WavInfo? {
        if (bytes.size < 44) return null
        fun u32(pos: Int) = (bytes[pos].toInt() and 0xff) or
            ((bytes[pos + 1].toInt() and 0xff) shl 8) or
            ((bytes[pos + 2].toInt() and 0xff) shl 16) or
            ((bytes[pos + 3].toInt() and 0xff) shl 24)
        fun u16(pos: Int) = (bytes[pos].toInt() and 0xff) or ((bytes[pos + 1].toInt() and 0xff) shl 8)
        if (String(bytes, 0, 4) != "RIFF") return null
        var channels = 1
        var rate = 16000
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4)
            val size = u32(pos + 4)
            if (id == "fmt ") {
                channels = u16(pos + 10)
                rate = u32(pos + 12)
            }
            if (id == "data") return WavInfo(rate, channels, pos + 8)
            pos += 8 + size + (size and 1)
        }
        return null
    }

    private fun prefs() = context.getSharedPreferences("injection-probe", Context.MODE_PRIVATE)

    companion object {
        const val KEY = "verdict4"
        private const val TAG = "PicoInjTest"
        private const val PHRASE = "Testing one two three. This is the Pico injection test."
    }
}
