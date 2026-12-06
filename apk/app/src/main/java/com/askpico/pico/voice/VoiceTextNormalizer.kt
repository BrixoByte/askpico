package com.askpico.pico.voice

import java.util.Locale

/** Device-STT corrections for Pico-specific phrases before text enters chat or tool parsing. */
object VoiceTextNormalizer {
    fun normalize(text: String): String {
        var result = text.trim()
        result = replaceGreeting(result, "hello google", "hello pico")
        result = replaceGreeting(result, "hey google", "hey pico")
        return result
    }

    private fun replaceGreeting(text: String, wrong: String, right: String): String {
        val lower = text.lowercase(Locale.US)
        val replacement = if (text.firstOrNull()?.isUpperCase() == true) {
            right.split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
        } else right
        return when {
            lower == wrong -> replacement
            lower.startsWith("$wrong ") -> replacement + text.substring(wrong.length)
            else -> text
        }
    }
}
