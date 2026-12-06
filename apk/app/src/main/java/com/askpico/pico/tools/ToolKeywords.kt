package com.askpico.pico.tools

/**
 * Offline tool matching (spec 3.8): simple keyword rules on the phone, English + Roman Urdu.
 * No match -> normal chat. Tools never activate on their own.
 */
object ToolKeywords {
    enum class Tool { QR, COMPRESS, CONVERT, NONE }

    private val qrWords = listOf("qr", "kyu aar", "code banao", "qr banao", "qr code")
    private val compressWords = listOf("compress", "chhota", "choti", "size kam", "photo compress", "tasveer chhoti", "compress karo")
    private val convertWords = listOf("convert", "badlo", "badal", "tabdeel", "pound", "kg", "kilogram", "mile", "kilometer", "celsius", "fahrenheit", "inch", "feet", "litre", "liter", "gallon", "تبدیل", "کلو", "کلوگرام", "گرام", "پاؤنڈ")

    fun match(text: String): Tool {
        val lower = text.lowercase()
        return when {
            qrWords.any { lower.contains(it) } -> Tool.QR
            compressWords.any { lower.contains(it) } -> Tool.COMPRESS
            convertWords.any { lower.contains(it) } -> Tool.CONVERT
            else -> Tool.NONE
        }
    }

    /** Extracts the QR payload: text after "qr" keywords or the whole message when short. */
    fun qrPayload(text: String): String {
        val lower = text.lowercase()
        val idx = qrWords.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: return text.trim()
        val after = text.substring(idx).replace(Regex("(?i)^qr( code)?( banao)?( for)?"), "").trim()
        return after.ifBlank { text.trim() }
    }
}
