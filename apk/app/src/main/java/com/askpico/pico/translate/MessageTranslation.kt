package com.askpico.pico.translate

import kotlinx.coroutines.tasks.await

/**
 * Source detection for display translation (spec 3.9).
 * Arabic-script languages matter here: ML Kit language-id runs first so Urdu and Arabic
 * are told apart properly; the script heuristic below is only the fallback for very
 * short or undetermined text.
 */
object MessageTranslation {
    private val identifier by lazy {
        com.google.mlkit.nl.languageid.LanguageIdentification.getClient()
    }

    /** Cached id results: identical messages never re-identify on scroll. */
    private val idCache = mutableMapOf<String, String>()

    /**
     * Identifies the source language tag (en/ur/hi/ar family). Falls back to the script
     * heuristic when the identifier is unsure — never returns null, display must not block.
     */
    suspend fun identifySourceTag(text: String): String {
        if (text.isBlank()) return "en"
        idCache[text]?.let { return it }
        val identified = runCatching {
            identifier.identifyLanguage(text).await()
        }.getOrNull()
        val tag = when {
            identified != null && identified != "und" -> identified.take(2)
            else -> detectSourceTag(text)
        }
        idCache[text] = tag
        return tag
    }

    /** Script-only heuristic — synchronous fallback and unit-testable pure logic. */
    fun detectSourceTag(text: String): String {
        var latin = 0
        var arabic = 0
        var devanagari = 0
        text.forEach { char ->
            when (Character.UnicodeScript.of(char.code)) {
                Character.UnicodeScript.LATIN -> latin++
                Character.UnicodeScript.ARABIC -> arabic++
                Character.UnicodeScript.DEVANAGARI -> devanagari++
                else -> Unit
            }
        }
        return when {
            devanagari > 0 && devanagari >= arabic && devanagari >= latin -> "hi"
            arabic > latin -> "ur"
            else -> "en"
        }
    }

    /** Translation only makes sense when the detected source differs from the display target. */
    fun shouldTranslate(text: String, displayTag: String): Boolean =
        text.isNotBlank() && detectSourceTag(text) != displayTag.take(2)
}
