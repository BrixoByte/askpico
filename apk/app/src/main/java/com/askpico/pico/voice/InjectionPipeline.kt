package com.askpico.pico.voice

import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Streams captured mic PCM into the recognizer through a pipe (EXTRA_AUDIO_SOURCE,
 * Android 13+). Capture is independent of recognizer sessions: the mic opens once per
 * hold, while each recognizer session gets its own pipe. A restart mid-hold therefore
 * loses nothing but a boundary chunk or two — unlike the classic path, where the
 * recognizer owns the mic and every restart drops whatever was said in between.
 *
 * Lifecycle per hold: begin() -> openPipe() per session -> closePipe() at release ->
 * end() when the turn is done.
 */
class InjectionPipeline {
    val capture = MicCapture()

    @Volatile private var writeEnd: ParcelFileDescriptor? = null
    @Volatile private var writeStream: OutputStream? = null
    @Volatile private var finishing = false
    private var writerThread: Thread? = null
    private val writerRunning = AtomicBoolean(false)

    fun begin() {
        finishing = false
        capture.start()
        if (writerRunning.get()) return
        writerRunning.set(true)
        val worker = Thread({
            while (writerRunning.get()) {
                val chunk = capture.poll(120)
                if (chunk == null) {
                    if (finishing) {
                        // Capture stopped and everything already captured has been written:
                        // only now is it safe to signal end-of-audio. Closing earlier would
                        // clip the user's final syllables, which sit in the queue at release.
                        closePipe()
                        writerRunning.set(false)
                    }
                    continue
                }
                val stream = writeStream ?: continue // no session open yet: pre-roll audio is noise
                try {
                    stream.write(chunk.data, 0, chunk.length)
                    stream.flush()
                } catch (t: Throwable) {
                    // Pipe closed mid-write during a session swap — the next chunk lands in the new pipe.
                    Log.d(TAG, "pipe write ended: ${t.javaClass.simpleName}")
                }
            }
        }, "pico-inject")
        writerThread = worker
        worker.start()
    }

    /** Release path: no new audio, but what is already captured must reach the recognizer first. */
    fun finishCapture() {
        finishing = true
        capture.stop()
    }

    /** A fresh pipe for one recognizer session. The returned read end goes into the intent. */
    fun openPipe(): ParcelFileDescriptor? {
        closePipe()
        return runCatching {
            val pipe = ParcelFileDescriptor.createPipe()
            writeEnd = pipe[1]
            writeStream = ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])
            pipe[0]
        }.getOrNull().also {
            if (it == null) Log.w(TAG, "createPipe failed")
        }
    }

    /** Signals end-of-audio to the recognizer; it finalizes whatever speech it heard. */
    fun closePipe() {
        val stream = writeStream
        writeStream = null
        writeEnd = null
        runCatching { stream?.close() }
    }

    fun end() {
        finishing = false
        closePipe()
        writerRunning.set(false)
        writerThread?.interrupt()
        writerThread = null
        capture.stop()
    }

    private companion object {
        const val TAG = "PicoInj"
    }
}
