package com.askpico.pico.translate

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * ML Kit display translation (spec 3.9, M24-M28).
 *
 * IMPORTANT: this is the CHAT DISPLAY language — different from the app UI language and
 * the voice language. Models download in the background, mobile data allowed, never block
 * chat or voice. Translation failure always falls back to the source text.
 */
class TranslationManager(private val context: Context) {
    enum class ModelState { READY, DOWNLOADING, FAILED, NOT_DOWNLOADED }

    data class LanguageStatus(val state: ModelState, val progress: Float = 0f)

    private val _statuses = MutableStateFlow<Map<String, LanguageStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, LanguageStatus>> = _statuses.asStateFlow()

    private val translators = mutableMapOf<Pair<String, String>, Translator>()

    /** In-memory translation cache: langpair+source text -> translated. Never re-translates on scroll. */
    private val cache = mutableMapOf<String, String>()

    /** Kicks off a model download when the user picks a display language. Never blocking. */
    fun ensureModel(languageTag: String) {
        val mlkitLang = mlkitLanguage(languageTag) ?: return
        val current = _statuses.value[languageTag]?.state
        if (current == ModelState.READY || current == ModelState.DOWNLOADING) return
        setStatus(languageTag, ModelState.DOWNLOADING)
        // Probe with a translator for English->target; models are per-language and shared across pairs.
        val translator = translator("en", languageTag) ?: run {
            setStatus(languageTag, ModelState.FAILED)
            return
        }
        val conditions = DownloadConditions.Builder().build() // mobile data allowed (spec)
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener { setStatus(languageTag, ModelState.READY) }
            .addOnFailureListener { setStatus(languageTag, ModelState.FAILED) }
    }

    fun retry(languageTag: String) = ensureModel(languageTag)

    /**
     * Translates [text] into [targetTag]. Returns null when the model is not ready or
     * translation fails — callers must then show the source text, never empty UI.
     */
    suspend fun translate(text: String, sourceTag: String, targetTag: String): String? {
        if (sourceTag == targetTag || text.isBlank()) return null
        val cacheKey = "$sourceTag|$targetTag|$text"
        cache[cacheKey]?.let { return it }
        val translator = translator(sourceTag, targetTag) ?: return null
        return runCatching {
            translator.translate(text).await()
        }.getOrNull()?.also { cache[cacheKey] = it }
    }

    fun isReady(languageTag: String): Boolean =
        _statuses.value[languageTag]?.state == ModelState.READY

    private fun translator(sourceTag: String, targetTag: String): Translator? {
        val source = mlkitLanguage(sourceTag) ?: return null
        val target = mlkitLanguage(targetTag) ?: return null
        val key = sourceTag to targetTag
        return translators.getOrPut(key) {
            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build())
        }
    }

    /** App tags (en/ur/hi/ar) -> ML Kit language codes. */
    private fun mlkitLanguage(tag: String): String? = when (tag.take(2)) {
        "en" -> TranslateLanguage.ENGLISH
        "ur" -> TranslateLanguage.URDU
        "hi" -> TranslateLanguage.HINDI
        "ar" -> TranslateLanguage.ARABIC
        else -> null
    }

    private fun setStatus(languageTag: String, state: ModelState) {
        _statuses.value = _statuses.value + (languageTag to LanguageStatus(state))
    }
}

/**
 * Hybrid streaming translation (spec 3.9):
 * - translate each completed sentence as it arrives,
 * - when the stream ends, one full-paragraph pass silently swaps in,
 * - the second pass is skipped for 1-2 sentence replies,
 * - code blocks and tables are never translated,
 * - voice output never waits for any of this.
 */
object HybridTranslation {
    /** Splits text into segments; code blocks and tables pass through untranslated. */
    fun segments(text: String): List<Pair<String, Boolean>> {
        val out = mutableListOf<Pair<String, Boolean>>()
        val codeBlock = Regex("```[\\s\\S]*?```")
        var last = 0
        codeBlock.findAll(text).forEach { match ->
            if (match.range.first > last) out.add(text.substring(last, match.range.first) to true)
            out.add(match.value to false)
            last = match.range.last + 1
        }
        if (last < text.length) out.add(text.substring(last) to true)
        // Tables: lines starting with | are excluded from translation.
        return out.flatMap { (segment, translatable) ->
            if (!translatable) listOf(segment to false)
            else segment.split('\n').fold(mutableListOf<Pair<String, Boolean>>()) { acc, line ->
                acc.add((line + "\n") to !line.trimStart().startsWith('|'))
                acc
            }
        }
    }

    fun sentenceCount(text: String): Int =
        text.split(Regex("[.!?۔؟]+\\s")).count { it.isNotBlank() }
}
