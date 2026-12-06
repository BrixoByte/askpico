package com.askpico.pico.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * SpeechRecognizer wrapper (spec 5.3):
 * - on-device first on Android 12+ (createOnDeviceSpeechRecognizer), default recognizer as fallback,
 * - EXTRA_LANGUAGE from the speak language (en-US or ur-PK),
 * - partial results forwarded for the small text under the mascot,
 * - mic amplitude forwarded for the listening glow ring.
 */
class SttEngine(
    private val context: Context,
    private val listener: Listener,
) {
    private val offlineUnavailable = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    interface Listener {
        fun onReady()
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onAmplitude(rms: Float)
        fun onError(code: Int)
        fun onEndOfSpeech()
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var generation = 0
    private var pendingStart: Runnable? = null
    private var endOfSpeech = false

    /**
     * Injection mode: instead of the recognizer owning the mic, we capture it ourselves
     * (VOICE_COMMUNICATION, with the device's call-grade noise suppression) and stream the
     * PCM through a pipe. Audio capture outlives individual recognizer sessions, so mid-hold
     * restarts stop losing what the user said in the restart gap. Enabled only after the
     * self-test proves this device's recognizer honors EXTRA_AUDIO_SOURCE.
     */
    var injectionEnabled = false
    val pipeline = InjectionPipeline()

    /** Starts mic capture for one hold. Safe to call repeatedly. */
    fun beginInjectionCapture() {
        if (injectionEnabled) pipeline.begin()
    }

    /** Stops capture when the turn is fully done (not merely at release — sessions may finalize after). */
    fun endInjectionCapture() {
        pipeline.end()
    }

    /** True while a session can still deliver a terminal result or error. */
    private var sessionOpen = false

    val available: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    /** True when on-device recognition exists (Android 12+); false means network is required. */
    val onDeviceAvailable: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(languageTag: String, preferOfflineRequested: Boolean = true) {
        val preferOffline = if (offlineUnavailable.contains(languageTag)) false else preferOfflineRequested
        val replacingSession = recognizer != null || pendingStart != null
        destroy()
        val session = ++generation
        if (replacingSession) {
            // The Google recognizer closes its remote mic session asynchronously. A short gap avoids
            // ERROR_RECOGNIZER_BUSY when the user retries quickly or the state machine restarts once.
            val task = Runnable {
                if (session == generation) startNow(languageTag, session, preferOffline)
            }
            pendingStart = task
            handler.postDelayed(task, 300L)
        } else {
            startNow(languageTag, session, preferOffline)
        }
    }

    private fun startNow(languageTag: String, session: Int, preferOffline: Boolean) {
        pendingStart = null
        // Use the system recognizer. Explicit createOnDeviceSpeechRecognizer is unreliable on
        // some OEM builds (TECNO/Android 16 test device returned no results); the system/Google
        // recognizer can still use its downloaded offline pack, and EXTRA_PREFER_OFFLINE asks for it.
        val rec = SpeechRecognizer.createSpeechRecognizer(context)
        usingOnDevice = false
        recognizer = rec
        endOfSpeech = false
        Log.i(TAG, "start language=$languageTag preferOffline=$preferOffline onDeviceAvailable=$onDeviceAvailable session=$session")
        rec.setRecognitionListener(object : RecognitionListener {
            private fun active() = session == generation

            override fun onReadyForSpeech(params: Bundle?) {
                if (!active()) return
                Log.i(TAG, "ready session=$session")
                listener.onReady()
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) {
                if (active()) listener.onAmplitude(rmsdB)
            }
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                if (!active()) return
                endOfSpeech = true
                Log.i(TAG, "endOfSpeech session=$session")
                listener.onEndOfSpeech()
            }
            override fun onError(error: Int) {
                if (!active()) {
                    Log.w(TAG, "stale recognizer error=$error session=$session ignored")
                    return
                }
                sessionOpen = false
                val missingLanguage = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                if (preferOffline && missingLanguage) {
                    Log.w(TAG, "offline language unavailable error=$error session=$session; retrying network")
                    offlineUnavailable.add(languageTag)
                    start(languageTag, preferOfflineRequested = false)
                    return
                }
                Log.w(TAG, "recognizer error=$error session=$session")
                listener.onError(error)
            }
            override fun onResults(results: Bundle?) {
                if (!active()) return
                sessionOpen = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    Log.i(TAG, "result session=$session length=${text.length}")
                    listener.onFinal(text)
                } else {
                    listener.onError(SpeechRecognizer.ERROR_NO_MATCH)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (!active()) return
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let {
                    if (it.isNotBlank()) listener.onPartial(it)
                }
            }
            override fun onSegmentResults(segmentResults: Bundle) {
                if (!active()) return
                val text = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    Log.i(TAG, "segment session=$session length=${text.length}")
                    listener.onFinal(text)
                }
            }
            override fun onEndOfSegmentedSession() {
                if (!active()) return
                sessionOpen = false
                Log.i(TAG, "endOfSegmentedSession session=$session")
                listener.onEndOfSpeech()
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        var pipeRead: android.os.ParcelFileDescriptor? = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Push-to-talk: the turn ends on thumb release, not on a short pause. Stretch the
            // silence windows so natural mid-sentence pauses don't finalize the segment early.
            // Word-loss fix: with a short silence timeout every pause ends the session, and
            // everything said during the restart gap is lost forever. Stretch the timeouts far
            // beyond the 60-second max hold so one session lives for the entire hold — no
            // restarts, no gaps, no dropped words. Turn-taking is owned by the app's own
            // 10-second silence logic; release/stopListening finalizes the session normally.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3_600_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3_600_000L)
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS)
            }
            if (preferOffline) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            if (injectionEnabled && android.os.Build.VERSION.SDK_INT >= 33) {
                val pipe = pipeline.openPipe()
                if (pipe != null) {
                    pipeRead = pipe
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
                    putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, MicCapture.SAMPLE_RATE)
                    Log.i(TAG, "injection pipe attached session=$session")
                } else {
                    Log.w(TAG, "injection pipe unavailable session=$session, recognizer falls back to mic")
                }
            }
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        runCatching { rec.startListening(intent) }
            .onSuccess {
                sessionOpen = true
                // The service holds its own duplicated fd through the binder; our copy can close.
                runCatching { pipeRead?.close() }
            }
            .onFailure {
                Log.w(TAG, "startListening failed")
                runCatching { pipeRead?.close() }
                listener.onError(SpeechRecognizer.ERROR_CLIENT)
            }
    }

    /**
     * Finalizes recognition. Returns true when a terminal result or error is still expected
     * from the live session — false when nothing more will arrive, either because no session
     * is live or because a pending restart was cancelled before it ever opened.
     */
    fun stop(): Boolean {
        val pending = pendingStart
        if (pending != null) {
            handler.removeCallbacks(pending)
            pendingStart = null
            generation++
            return false
        }
        if (!sessionOpen) return false
        if (injectionEnabled) {
            // Ending the audio stream is what finalizes an injection session — but only after
            // the already-captured tail has been written, or the last syllables clip.
            pipeline.finishCapture()
        }
        if (!endOfSpeech) {
            runCatching { recognizer?.stopListening() }
        }
        return true
    }

    fun cancel() {
        generation++
        pendingStart?.let { handler.removeCallbacks(it) }
        pendingStart = null
        sessionOpen = false
        runCatching { recognizer?.cancel() }
    }

    fun destroy() {
        generation++
        pendingStart?.let { handler.removeCallbacks(it) }
        pendingStart = null
        sessionOpen = false
        if (injectionEnabled) pipeline.closePipe()
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    private companion object {
        const val TAG = "PicoStt"
    }
}
