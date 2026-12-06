package com.askpico.pico.voice

import android.util.Log
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/**
 * On-device English brain pipeline (owner decision): the model reasons and answers in
 * English where it is strongest; input and output cross to the user's language through
 * ML Kit on-device translation — free, offline-capable after a one-time ~30 MB download.
 * Every failure falls back to the untranslated text so a translation problem can never
 * block a reply.
 */
object PicoTranslator {
    private const val TAG = "PicoTranslate"

    private val urToEn by lazy {
        Translation.getClient(TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.URDU)
            .setTargetLanguage(TranslateLanguage.ENGLISH)
            .build())
    }

    private val enToUr by lazy {
        Translation.getClient(TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.URDU)
            .build())
    }

    private suspend fun translate(client: com.google.mlkit.nl.translate.Translator, text: String): String? {
        if (text.isBlank()) return null
        return runCatching {
            client.downloadModelIfNeeded().await()
            client.translate(text).await()
        }.onFailure {
            Log.w(TAG, "translate failed: ${it.javaClass.simpleName}")
        }.getOrNull()
    }

    /** Urdu user input → English for the model. Null means untranslatable; caller uses original. */
    suspend fun toEnglish(text: String): String? = translate(urToEn, text)

    /** English model output → Urdu for display and speech. Null means untranslatable. */
    suspend fun toUrdu(text: String): String? = translate(enToUr, text)
}
