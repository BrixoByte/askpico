package com.askpico.pico.tools

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * On-device clock answers (owner request): what time / what day / what date questions are
 * answered from the phone's own clock, never the model — instant, free, and exactly as
 * specific as the question. Asking only about the day never volunteers the date.
 *
 * Detection is deliberately conservative: "what time does the store open" must NOT match,
 * because the phone cannot know. Only present-moment phrasing is accepted.
 */
object TimeDateTool {
    enum class Part { TIME, DAY, DATE }

    // Loose matching (owner request): people rarely ask in perfect grammar — "whats time now",
    // "time batao", "aj kya din" must all resolve. The trick is residue analysis, like a tiny
    // local translator: strip filler/question words, and look at what content is left.
    // Only clock tokens left -> the phone answers. Anything else left ("store open",
    // "meeting", "london") -> not a clock question, it goes to the model.

    private val fillers = setOf(
        "what", "whats", "what's", "is", "it", "its", "the", "a", "an", "now", "today",
        "tell", "told", "me", "can", "you", "could", "would", "please", "hey", "hello", "hi", "pico",
        "current", "currently", "do", "does", "know", "wanna", "want", "show", "check", "exact",
        "right", "of", "in", "on", "at", "for", "to", "and", "also", "quickly", "week",
        "kya", "kyun", "hai", "hain", "ka", "ki", "ke", "mujhe", "muje", "batao", "bata", "batayein", "bataen",
        "abhi", "aj", "aaj", "kitne", "kitna", "kitni", "kaun", "konsa", "sa", "kon", "ye", "wo", "hue", "ho", "huye", "huay", "gaya",
        "کیا", "کیاہے", "ہے", "ہیں", "مجھے", "بتاؤ", "بتا", "بتائیں", "ابھی", "آج", "کتنے", "کتنا", "کون", "سا", "یہ", "وہ", "کا", "کی", "کے",
    )

    private val timeTokens = setOf("time", "tym", "waqt", "baje", "bajay", "hour", "clock", "watch", "ٹائم", "وقت", "بجے", "گھڑی")
    private val dayTokens = setOf("day", "din", "weekday", "دن")
    private val dateTokens = setOf("date", "tarikh", "tareekh", "tareek", "تاریخ")

    // Roman Urdu spelling is unstable across speakers and STT passes (batao/bataye/batain/
    // bataein/bataen), so filler detection uses prefixes for the high-variance verb forms.
    private val fillerPrefixes = listOf("bata", "kitn", "kaun", "kons", "mujh", "muje")

    private fun isFiller(token: String): Boolean =
        token in fillers || fillerPrefixes.any { token.startsWith(it) }

    private fun isClockToken(token: String): Boolean =
        token in timeTokens || token in dayTokens || token in dateTokens

    /** Content tokens left after stripping fillers/noise — empty means nothing was asked. */
    fun residue(text: String): List<String> {
        val tokens = text.lowercase()
            .replace(Regex("[?!.,;:'\"“”؟]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        // Clock tokens always count as content even when short (Urdu دن is two letters);
        // other short fragments (th, teh, plz) are STT noise, not content.
        return tokens.filter { isClockToken(it) || (it.length > 2 && !isFiller(it)) }
    }

    /** True when the text mentions time/day/date words at all — used for near-miss debug logs. */
    fun hasClockToken(text: String): Boolean {
        val tokens = text.lowercase().split(Regex("\\s+"))
        return tokens.any { isClockToken(it) }
    }

    /** The clock parts the question asks about, or null when anything beyond clock words is left. */
    fun match(text: String): Set<Part>? {
        val content = residue(text)
        if (content.isEmpty()) return null
        val parts = mutableSetOf<Part>()
        for (token in content) {
            when (token) {
                in timeTokens -> parts.add(Part.TIME)
                in dayTokens -> parts.add(Part.DAY)
                in dateTokens -> parts.add(Part.DATE)
                else -> return null // real content the clock cannot answer: leave it to the model
            }
        }
        return parts.takeIf { it.isNotEmpty() }
    }

    /** Spoken answer covering exactly the asked parts, in English or Urdu. */
    fun answer(parts: Set<Part>, now: Calendar = Calendar.getInstance(), urdu: Boolean = false): String {
        val sentences = mutableListOf<String>()
        if (Part.TIME in parts) sentences.add(timeSentence(now, urdu))
        if (Part.DAY in parts) sentences.add(daySentence(now, urdu))
        if (Part.DATE in parts) sentences.add(dateSentence(now, urdu))
        return sentences.joinToString(" ")
    }

    private fun timeSentence(now: Calendar, urdu: Boolean): String {
        val hour12 = now.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = now.get(Calendar.MINUTE)
        val am = now.get(Calendar.AM_PM) == Calendar.AM
        return if (urdu) {
            val period = if (am) "صبح" else "شام"
            if (minute == 0) "ابھی $hour12 بجے ہیں، $period کا وقت ہے"
            else "ابھی $hour12 بج کر $minute منٹ ہیں، $period کا وقت ہے"
        } else {
            val period = if (am) "AM" else "PM"
            if (minute == 0) "It's $hour12 o'clock $period."
            else "It's $hour12:${minute.toString().padStart(2, '0')} $period."
        }
    }

    private val urduDays = mapOf(
        Calendar.SUNDAY to "اتوار",
        Calendar.MONDAY to "پیر",
        Calendar.TUESDAY to "منگل",
        Calendar.WEDNESDAY to "بدھ",
        Calendar.THURSDAY to "جمعرات",
        Calendar.FRIDAY to "جمعہ",
        Calendar.SATURDAY to "ہفتہ",
    )

    private val urduMonths = listOf(
        "جنوری", "فروری", "مارچ", "اپریل", "مئی", "جون",
        "جولائی", "اگست", "ستمبر", "اکتوبر", "نومبر", "دسمبر",
    )

    private fun daySentence(now: Calendar, urdu: Boolean): String {
        val dayOfWeek = now.get(Calendar.DAY_OF_WEEK)
        return if (urdu) {
            "آج ${urduDays[dayOfWeek]} ہے"
        } else {
            val day = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now.time)
            "It's $day."
        }
    }

    private fun dateSentence(now: Calendar, urdu: Boolean): String {
        val dayOfMonth = now.get(Calendar.DAY_OF_MONTH)
        val month = now.get(Calendar.MONTH)
        val year = now.get(Calendar.YEAR)
        return if (urdu) {
            "آج $dayOfMonth ${urduMonths[month]} $year ہے"
        } else {
            val monthName = SimpleDateFormat("MMMM", Locale.ENGLISH).format(now.time)
            "It's $monthName $dayOfMonth, $year."
        }
    }
}
