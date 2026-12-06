package com.askpico.pico.tools

/**
 * Voice-language enforcement (owner request): replies must stay in the selected voice
 * language. Detection is script-based, which is the only reliable signal available —
 * when English STT hears German it produces garbled English phonetics, so Latin-script
 * foreign languages are undetectable; but Urdu (Arabic script), Chinese, Korean,
 * Russian, Hindi and every other non-Latin script are unmistakable.
 *
 * Romanized Urdu in English mode is undetectable for the same reason; there the strict
 * reply-language prompt still keeps the answer in the selected language.
 */
object LanguageGuard {
    enum class Verdict { MATCH, OTHER_SUPPORTED, UNSUPPORTED }

    private fun isArabicScript(c: Char): Boolean =
        c in '؀'..'ۿ' || c in 'ݐ'..'ݿ' || c in 'ﭐ'..'﷿' || c in 'ﹰ'..'﻿'

    private fun isLatin(c: Char): Boolean = c in 'a'..'z' || c in 'A'..'Z' || c in 'À'..'ɏ'

    private fun isUnsupportedScript(c: Char): Boolean =
        c in 'Ѐ'..'ӿ' || // Cyrillic
        c in '一'..'鿿' || // Han
        c in '가'..'힣' || c in 'ᄀ'..'ᄿ' || // Hangul
        c in '぀'..'ヿ' || // Kana
        c in 'ऀ'..'ॿ' || // Devanagari
        c in 'ก'..'๿' || // Thai
        c in 'Ͱ'..'Ͽ' || // Greek
        c in '֐'..'׿' // Hebrew

    data class Counts(val latin: Int, val arabic: Int, val unsupported: Int)

    fun count(text: String): Counts {
        var latin = 0
        var arabic = 0
        var unsupported = 0
        for (c in text) {
            when {
                isArabicScript(c) -> arabic++
                isLatin(c) -> latin++
                isUnsupportedScript(c) -> unsupported++
            }
        }
        return Counts(latin, arabic, unsupported)
    }

    fun check(text: String, urduSelected: Boolean): Verdict {
        val counts = count(text)
        val total = counts.latin + counts.arabic + counts.unsupported
        if (total == 0) return Verdict.MATCH
        // A fifth of letters in a non-Latin non-Arabic script means another language entirely.
        if (counts.unsupported * 5 >= total && counts.unsupported >= 3) return Verdict.UNSUPPORTED
        return if (urduSelected) {
            // Urdu speech transcribes in Arabic script; a Latin majority means English.
            // Loanwords stay minority in genuine Urdu speech, so a strict majority is safe.
            if (counts.latin > counts.arabic && counts.latin >= 6) Verdict.OTHER_SUPPORTED else Verdict.MATCH
        } else {
            // English mode: Arabic-script letters can only be Urdu speech.
            if (counts.arabic >= 4) Verdict.OTHER_SUPPORTED else Verdict.MATCH
        }
    }

    /** Spoken instruction in the SELECTED language when the user speaks the other supported one. */
    fun switchInstruction(urduSelected: Boolean): String =
        if (urduSelected) {
            "آپ انگریزی بول رہے ہیں، لیکن میری آواز اردو ہے۔ براہ کرم سیٹنگ میں voice language انگریزی منتخب کریں، یا اردو میں پوچھیں۔"
        } else {
            "You are speaking Urdu, but my voice language is English. Please switch the voice language to Urdu in settings, or ask me in English."
        }

    /** Spoken refusal in the SELECTED language for languages Pico cannot speak at all. */
    fun unsupportedMessage(urduSelected: Boolean): String =
        if (urduSelected) {
            "معذرت، پیکو ابھی اس زبان کو سپورٹ نہیں کرتا۔ پیکو صرف انگریزی اور اردو بول سکتا ہے۔"
        } else {
            "Sorry, Pico does not support this language yet. Pico can only speak English and Urdu."
        }
}
