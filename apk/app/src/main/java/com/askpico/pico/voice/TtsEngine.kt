package com.askpico.pico.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.UUID

/**
 * System TextToSpeech wrapper (spec 5.4):
 * - voice chosen from tts.voices by locale with isNetworkConnectionRequired == false,
 * - a network-only voice is never used silently (setup card instead),
 * - sentence queue: QUEUE_ADD so the first sentence plays as soon as it completes,
 *   QUEUE_FLUSH only for stop,
 * - Urdu text is never read by an English voice: if the Urdu offline voice is missing,
 *   Urdu sentences are dropped from speech and the setup card shows.
 */
class TtsEngine(
    context: Context,
    private val listener: Listener,
) {
    interface Listener {
        fun onReady()
        fun onSentenceDone(sentenceId: String)
        fun onError()
    }

    data class VoiceStatus(
        val engineReady: Boolean = false,
        val englishOffline: Boolean = false,
        val urduOffline: Boolean = false,
    )

    private var tts: TextToSpeech? = null
    private var ready = false
    private var englishVoice: Voice? = null
    private var urduVoice: Voice? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                scanVoices()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId != null) listener.onSentenceDone(utteranceId)
                    }
                    @Deprecated("deprecated")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId != null) listener.onSentenceDone(utteranceId)
                    }
                })
                listener.onReady()
            } else {
                listener.onError()
            }
        }
    }

    fun status() = VoiceStatus(
        engineReady = ready,
        englishOffline = englishVoice != null,
        urduOffline = urduVoice != null,
    )

    private fun scanVoices() {
        val voices = tts?.voices ?: return
        englishVoice = pickVoice(voices, Locale.US) ?: pickVoice(voices, Locale.ENGLISH)
        urduVoice = pickVoice(voices, Locale.forLanguageTag("ur-PK")) ?: pickVoice(voices, Locale.forLanguageTag("ur"))
    }

    /** Offline voices only: network voices are never selected silently (spec 5.4). */
    private fun pickVoice(voices: Set<Voice>, locale: Locale): Voice? =
        voices.filter { voice ->
            !voice.isNetworkConnectionRequired &&
                voice.locale.language == locale.language &&
                !voice.features.contains("notInstalled")
            // Some engines report installed state differently; isNetworkConnectionRequired is the reliable signal.
        }.maxByOrNull { voice -> if (voice.locale.country == locale.country) 2 else 1 }

    /**
     * Queues one sentence. Returns the utterance id, or null when the sentence is unspeakable
     * (e.g. Urdu text without the Urdu offline voice — never read by an English voice).
     */
    fun speak(sentence: String, languageTag: String): String? {
        val engine = tts ?: return null
        if (!ready) return null
        val voice = if (languageTag.startsWith("ur")) urduVoice else englishVoice
        if (voice == null) {
            // Urdu missing -> caller shows the setup card; English missing -> nothing speakable.
            return null
        }
        engine.voice = voice
        val id = UUID.randomUUID().toString()
        engine.speak(sentence, TextToSpeech.QUEUE_ADD, null, id)
        return id
    }

    /** Hard stop: QUEUE_FLUSH semantics, used only for interrupt/leave (spec 5.4). */
    fun stop() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}
