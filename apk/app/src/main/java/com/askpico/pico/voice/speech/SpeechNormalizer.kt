package com.askpico.pico.voice.speech

import com.askpico.pico.voice.SpeakableText

/**
 * Layer 2 — turns reply text into what should be said. Rules are per language on purpose
 * (doc: English and Urdu must not share one ruleset). English reads numbers, decimals, times,
 * percent and currency in words. Urdu converts percent, currency, symbols and acronyms; Urdu
 * number words are not generated yet, so Urdu digits are left for the engine to read.
 */
object SpeechNormalizer {
    private val emailRegex = Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")
    private val urlRegex = Regex("""https?://\S+|www\.\S+""")
    private val parenRegex = Regex("""\(([^()]{1,120})\)""")
    private val currencyRegex = Regex("""Rs\.?\s*(\d{1,3}(?:,\d{3})+|\d+)""")
    private val percentRegex = Regex("""(\d+(?:\.\d+)?)\s*%""")
    private val timeRegex = Regex("""\b(\d{1,2}):(\d{2})\s*([AaPp][Mm])?\b""")
    private val decimalRegex = Regex("""\b(\d+)\.(\d+)\b""")
    private val groupedIntRegex = Regex("""\b\d{1,3}(?:,\d{3})+\b""")
    private val intRegex = Regex("""\b\d{1,9}\b""")

    private val englishAcronyms = mapOf("API" to "A P I", "URL" to "U R L", "AI" to "A I", "PDF" to "P D F", "SMS" to "S M S", "OTP" to "O T P")
    private val urduAcronyms = mapOf("API" to "aye pee aye", "URL" to "you are el", "AI" to "ay ai", "PDF" to "pee dee ef", "SMS" to "es em es", "OTP" to "oh tee pee")

    fun normalize(text: String, urdu: Boolean): String {
        var out = emailRegex.replace(text, if (urdu) "email address di gayi hai" else "an email address is shared")
        out = urlRegex.replace(out, if (urdu) "link di gayi hai" else "a link is shared")
        out = parenRegex.replace(out) { ", ${it.groupValues[1]}," }
        out = currencyRegex.replace(out) { m ->
            val amount = m.groupValues[1].replace(",", "")
            if (urdu) "$amount rupay" else "${numberWords(amount)} rupees"
        }
        out = out.replace("&", if (urdu) " aur " else " and ")
            .replace("+", " plus ")
            .replace("=", if (urdu) " barabar " else " equals ")
        out = percentRegex.replace(out) { m ->
            if (urdu) "${m.groupValues[1]} fi sadi" else "${decimalOrWords(m.groupValues[1])} percent"
        }
        out = acronyms(out, urdu)
        out = SpeakableText.clean(out)
        if (!urdu) out = englishNumbers(out)
        return out
    }

    private fun acronyms(text: String, urdu: Boolean): String {
        var out = text
        for ((short, spoken) in if (urdu) urduAcronyms else englishAcronyms) {
            out = out.replace(Regex("\\b$short\\b"), spoken)
        }
        return out
    }

    private fun englishNumbers(text: String): String {
        var out = timeRegex.replace(text) { m ->
            val hour = m.groupValues[1].toInt()
            val minute = m.groupValues[2].toInt()
            val meridiem = m.groupValues[3].uppercase()
            val hourWords = numberWords(hour.toString())
            val suffix = if (meridiem.isBlank()) "" else " $meridiem"
            if (minute == 0) "$hourWords o'clock$suffix" else "$hourWords ${numberWords(minute.toString())}$suffix"
        }
        out = groupedIntRegex.replace(out) { numberWords(it.value.replace(",", "")) }
        out = decimalRegex.replace(out) { "${numberWords(it.groupValues[1])} point ${digitWords(it.groupValues[2])}" }
        out = intRegex.replace(out) { numberWords(it.value) }
        return out
    }

    private fun decimalOrWords(value: String): String {
        val parts = value.split('.')
        return if (parts.size == 2) "${numberWords(parts[0])} point ${digitWords(parts[1])}" else numberWords(value)
    }

    private fun digitWords(digits: String): String = digits.map { SMALL[it - '0'] }.joinToString(" ")

    private val SMALL = arrayOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
    private val TEENS = arrayOf("ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
    private val TENS = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    /** English words for a non-negative integer up to 999,999,999,999. */
    fun numberWords(digits: String): String {
        val n = digits.trimStart('0').ifEmpty { "0" }.toLongOrNull() ?: return digits
        if (n == 0L) return "zero"
        val scales = listOf(1_000_000_000L to "billion", 1_000_000L to "million", 1_000L to "thousand", 1L to "")
        val words = mutableListOf<String>()
        var rest = n
        for ((value, name) in scales) {
            val chunk = rest / value
            rest %= value
            if (chunk == 0L) continue
            words.add(hundreds(chunk.toInt()) + if (name.isEmpty()) "" else " $name")
        }
        return words.joinToString(" ")
    }

    private fun hundreds(n: Int): String {
        val h = n / 100
        val r = n % 100
        val tail = when {
            r == 0 -> ""
            r < 10 -> SMALL[r]
            r < 20 -> TEENS[r - 10]
            else -> TENS[r / 10] + if (r % 10 != 0) "-${SMALL[r % 10]}" else ""
        }
        return when {
            h == 0 -> tail
            tail.isEmpty() -> "${SMALL[h]} hundred"
            else -> "${SMALL[h]} hundred and $tail"
        }
    }
}
