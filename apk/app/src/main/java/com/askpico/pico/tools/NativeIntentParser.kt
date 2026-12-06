package com.askpico.pico.tools

/**
 * Native mini-feature parsing (spec 7): keyword rules on the phone, English + Roman Urdu.
 * Everything here is a pure parse — the action itself always waits for the in-app confirm step.
 */
sealed interface NativeAction {
    data class Call(val number: String) : NativeAction
    data class Timer(val seconds: Int) : NativeAction
    object CancelTimer : NativeAction
    data class Alarm(val hour: Int, val minute: Int) : NativeAction
    data class CancelAlarm(val hour: Int?, val minute: Int?) : NativeAction
    object ListAlarms : NativeAction
    data class Share(val text: String) : NativeAction
}

object NativeIntentParser {
    // Urdu-mode STT writes in Arabic script, so every keyword family carries its Urdu-script
    // twins — this IS the local translation step (owner decision): whatever the supported
    // input language, the command resolves to the same English-shaped action on-device.
    private val callWords = listOf("call karo", "call lagao", "ko call", "call", "dial", "phone karo", "کال", "فون کر")
    private val timerWords = listOf("timer lagao", "timer set", "set timer", "timer", "time", "ٹائمر")
    private val shareWords = listOf("whatsapp", "share karo", "share", "bhejo", "forward karo", "واٹس ایپ", "شیئر", "بھیجو")

    private val phoneRegex = Regex("""\+?\d[\d\s\-()]{5,}\d""")
    private val timeRegex = Regex("""(\d{1,2})(?:[.:](\d{2}))?\s*(am|pm|baje|bajay)?""")
    private val durationRegex = Regex("""(\d+)\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?|ghanta|ghantay|minit|sekand|منٹ|سیکنڈ|گھنٹہ|گھنٹے)""")

    fun parse(text: String): NativeAction? {
        val normalized = normalizeDigits(text)
        val lower = normalized.lowercase()
        return when {
            isTimerCancel(lower) -> NativeAction.CancelTimer
            isAlarmList(lower) -> NativeAction.ListAlarms
            isAlarmCancel(lower) -> {
                val timed = parseAlarmTime(lower)
                if (timed != null) NativeAction.CancelAlarm(timed.first, timed.second) else NativeAction.CancelAlarm(null, null)
            }
            alarmWords.any { lower.contains(it) } -> parseAlarmTime(lower)?.let { NativeAction.Alarm(it.first, it.second) }
            timerWords.any { lower.contains(it) } -> parseTimer(lower)
            callWords.any { lower.contains(it) } -> parseCall(normalized)
            shareWords.any { lower.contains(it) } -> parseShare(normalized, lower)
            else -> null
        }
    }

    private fun normalizeDigits(text: String): String = buildString(text.length) {
        text.forEach { ch ->
            append(
                when (ch) {
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch
                },
            )
        }
    }

    private fun parseCall(text: String): NativeAction.Call? {
        val match = phoneRegex.find(text) ?: return null
        val digits = match.value.filter { it.isDigit() || it == '+' }
        return if (digits.count { it.isDigit() } >= 7) NativeAction.Call(digits) else null
    }

    private val alarmWords = listOf("alarm lagao", "alarm set", "set alarm", "alarm", "uthana", "jagao", "uthao", "الارم", "جگا", "اٹھا")

    private val wordNumbers = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "ek" to 1, "do" to 2, "teen" to 3, "char" to 4, "chaar" to 4, "paanch" to 5, "panch" to 5,
        "cheh" to 6, "chhay" to 6, "saat" to 7, "sat" to 7, "aath" to 8, "nau" to 9,
        "das" to 10, "gyara" to 11, "gyarah" to 11, "bara" to 12, "barah" to 12,
    )

    private fun meridiemHint(lower: String): String? = when {
        listOf("subah", "subh", "sehar", "fajr", "morning").any { lower.contains(it) } -> "am"
        listOf("shaam", "sham", "raat", "rat", "dopahar", "evening", "night", "afternoon").any { lower.contains(it) } -> "pm"
        else -> null
    }

    /** Returns (hour24, minute) for digit and word-number clock times, or null. */
    private fun parseAlarmTime(lower: String): Pair<Int, Int>? {
        val matches = timeRegex.findAll(lower).filter { it.value.isNotBlank() && !durationRegex.containsMatchIn(it.value) }.toList()
        for ((index, match) in matches.withIndex()) {
            val hourRaw = match.groupValues[1].toIntOrNull() ?: continue
            if (hourRaw == 0 || hourRaw > 24) continue
            var minute = match.groupValues[2].toIntOrNull() ?: 0
            if (minute > 59) continue
            if (match.groupValues[2].isBlank() && index + 1 < matches.size) {
                // "10 11" / "5 7 pm": speech rarely keeps the colon — a small trailing
                // number right after the hour is the minutes. Guard against durations
                // like "5 minute baad" by skipping values glued to a time unit.
                val next = matches[index + 1]
                val minuteCandidate = next.groupValues[1].toIntOrNull()
                val afterNext = lower.substring((lower.indexOf(next.value) + next.value.length).coerceAtMost(lower.length)).take(12)
                val gluedToUnit = afterNext.trimStart().startsWith("minute") || afterNext.trimStart().startsWith("min") ||
                    afterNext.trimStart().startsWith("hour") || afterNext.trimStart().startsWith("second") ||
                    afterNext.trimStart().startsWith("منٹ") || afterNext.trimStart().startsWith("گھنٹ")
                if (minuteCandidate != null && minuteCandidate in 0..59 && !gluedToUnit) {
                    minute = minuteCandidate
                }
            }
            val meridiem = match.groupValues[3]
            val hint = if (meridiem == "am" || meridiem == "pm") meridiem else meridiemHint(lower)
            val hour = when {
                hint == "pm" && hourRaw < 12 -> hourRaw + 12
                hint == "am" && hourRaw == 12 -> 0
                else -> hourRaw % 24
            }
            return hour to minute
        }
        val tokens = lower.split(Regex("\\s+"))
        var hourRaw: Int? = null
        val wordMatches = mutableListOf<Int>()
        for (token in tokens) {
            val cleaned = token.filter { it.isLetter() }
            val value = wordNumbers[cleaned] ?: continue
            if (value in 1..12) wordMatches.add(value)
        }
        if (wordMatches.isNotEmpty()) hourRaw = wordMatches.first()
        if (hourRaw == null) return null
        var minute = wordMatches.drop(1).firstOrNull { it in 0..59 } ?: 0
        when {
            tokens.any { it.startsWith("sawa") } -> minute = 15
            tokens.any { it.startsWith("saade") || it.startsWith("sade") || it == "half" } -> minute = 30
            tokens.any { it.startsWith("paune") || it.startsWith("pone") } -> {
                minute = 45
                hourRaw = if (hourRaw == 1) 12 else hourRaw - 1
            }
        }
        if (minute == 0) {
            val marked = lower.contains("baje") || lower.contains("bajay") || lower.contains("am") ||
                lower.contains("pm") || lower.contains("oclock") || meridiemHint(lower) != null
            if (!marked) return null
        }
        val hint = meridiemHint(lower)
        val hour = when {
            (hint == "pm" || lower.contains(" pm")) && hourRaw < 12 -> hourRaw + 12
            (hint == "am" || lower.contains(" am")) && hourRaw == 12 -> 0
            else -> hourRaw % 24
        }
        return hour to minute
    }

    private fun isAlarmCancel(lower: String): Boolean {
        val mentionsAlarm = alarmWords.any { lower.contains(it) }
        val cancels = listOf("stop", "cancel", "band", "rok", "khatam", "off", "delete", "remove", "hata").any { lower.contains(it) }
        return mentionsAlarm && cancels
    }

    private fun isAlarmList(lower: String): Boolean {
        val mentionsAlarm = alarmWords.any { lower.contains(it) }
        val asks = listOf("dikhao", "batao", "list", "show", "kaun se", "kitne", "mere", "my alarms", "all alarm").any { lower.contains(it) }
        val cancels = listOf("stop", "cancel", "band", "off", "delete", "remove").any { lower.contains(it) }
        return mentionsAlarm && asks && !cancels
    }

    private fun isTimerCancel(lower: String): Boolean {
        val mentionsTimer = lower.contains("timer") || lower.contains("ٹائمر")
        val cancels = listOf("stop", "cancel", "band", "rok", "khatam", "khatar", "بند", "روک", "منسوخ").any { lower.contains(it) }
        return mentionsTimer && cancels
    }

    private fun parseTimer(lower: String): NativeAction.Timer? {
        val match = durationRegex.find(lower) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        if (amount <= 0) return null
        val unit = match.groupValues[2]
        val seconds = when {
            unit.startsWith("hour") || unit.startsWith("hr") || unit.startsWith("ghanta") || unit.startsWith("ghantay") || unit == "گھنٹہ" || unit == "گھنٹے" -> amount * 3600
            unit.startsWith("min") || unit.startsWith("minit") || unit == "منٹ" -> amount * 60
            else -> amount
        }
        if (seconds > 24 * 3600) return null
        return NativeAction.Timer(seconds)
    }

    private fun parseShare(text: String, lower: String): NativeAction.Share? {
        val idx = shareWords.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: return null
        val after = text.substring(idx).replace(Regex("(?i)^((whatsapp)( par| pe| per)?|share karo|share|bhejo|forward karo)"), "").trim()
        val payload = after.ifBlank { null } ?: return null
        if (payload.length < 3) return null
        return NativeAction.Share(payload)
    }

    /** Short human summary used in the confirm card and spoken question. */
    fun describe(action: NativeAction): String = when (action) {
        is NativeAction.Call -> "call " + action.number
        is NativeAction.Timer -> {
            val mins = action.seconds / 60
            if (mins >= 1 && action.seconds % 60 == 0) "start a $mins minute timer" else "start a ${action.seconds} second timer"
        }
        NativeAction.CancelTimer -> "stop the timer"
        is NativeAction.Alarm -> "set an alarm for %d:%02d".format(action.hour, action.minute)
        is NativeAction.CancelAlarm -> "turn off the alarm"
        NativeAction.ListAlarms -> "show my alarms"
        is NativeAction.Share -> "share this on WhatsApp"
    }
}
