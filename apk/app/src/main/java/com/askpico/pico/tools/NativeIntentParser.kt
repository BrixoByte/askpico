package com.askpico.pico.tools

/**
 * Native mini-feature parsing (spec 7): keyword rules on the phone, English + Roman Urdu.
 * Everything here is a pure parse — the action itself always waits for the in-app confirm step.
 */
sealed interface NativeAction {
    data class Call(val number: String) : NativeAction
    data class Alarm(val hour: Int, val minute: Int) : NativeAction
    data class Timer(val seconds: Int) : NativeAction
    object CancelTimer : NativeAction
    data class CancelAlarm(val hour: Int?, val minute: Int?) : NativeAction
    data class Share(val text: String) : NativeAction
}

object NativeIntentParser {
    // Urdu-mode STT writes in Arabic script, so every keyword family carries its Urdu-script
    // twins — this IS the local translation step (owner decision): whatever the supported
    // input language, the command resolves to the same English-shaped action on-device.
    private val callWords = listOf("call karo", "call lagao", "ko call", "call", "dial", "phone karo", "کال", "فون کر")
    private val alarmWords = listOf("alarm lagao", "alarm set", "set alarm", "alarm", "uthana", "jagao", "uthao", "الارم", "جگا", "اٹھا")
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
            isAlarmCancel(lower) -> {
                val timed = parseAlarm(lower)
                if (timed != null) NativeAction.CancelAlarm(timed.hour, timed.minute) else NativeAction.CancelAlarm(null, null)
            }
            alarmWords.any { lower.contains(it) } -> parseAlarm(lower)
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

    // Spoken alarms almost never carry digits — "saat baje ka alarm lagao", "wake me at seven".
    // Word numbers (English + Roman Urdu) and part-of-day hints resolve those; without them
    // every naturally spoken alarm fell through to the model, which then lectured the user
    // about setting alarms manually instead of setting one.
    private val wordNumbers = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6,
        "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
        "ek" to 1, "do" to 2, "teen" to 3, "tin" to 3, "char" to 4, "chaar" to 4,
        "paanch" to 5, "panch" to 5, "cheh" to 6, "chhay" to 6, "chhe" to 6,
        "saat" to 7, "sat" to 7, "aath" to 8, "ath" to 8, "nau" to 9, "nauh" to 9,
        "das" to 10, "gyara" to 11, "gyarah" to 11, "bara" to 12, "barah" to 12,
        "ایک" to 1, "دو" to 2, "تین" to 3, "چار" to 4, "پانچ" to 5, "چھے" to 6,
        "سات" to 7, "آٹھ" to 8, "نو" to 9, "دس" to 10, "گیارہ" to 11, "بارہ" to 12,
    )

    private fun meridiemHint(lower: String): String? = when {
        listOf("subah", "subh", "sehar", "fajr", "morning", "صبح", "سحر", "فجر").any { lower.contains(it) } -> "am"
        listOf("shaam", "sham", "raat", "rat", "dopahar", "dophar", "evening", "night", "noon", "afternoon", "شام", "رات", "دوپہر").any { lower.contains(it) } -> "pm"
        else -> null
    }

    private fun parseAlarm(lower: String): NativeAction.Alarm? {
        if (durationRegex.containsMatchIn(lower) && !lower.contains("baje") && !lower.contains("bajay") && !lower.contains("oclock") && !lower.contains("o'clock")) {
            // Duration-shaped ("5 minute ka alarm") is really timer territory; clock-time
            // markers (baje/o'clock) override that judgment.
            if (!timeRegex.containsMatchIn(lower)) return null
        }
        // Digit-shaped clock times first.
        val matches = timeRegex.findAll(lower).filter { it.value.isNotBlank() && !durationRegex.containsMatchIn(it.value) }.toList()
        for (match in matches) {
            val hourRaw = match.groupValues[1].toIntOrNull() ?: continue
            if (hourRaw == 0 || hourRaw > 24) continue
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            if (minute > 59) continue
            val meridiem = match.groupValues[3].ifBlank { meridiemHint(lower) ?: "" }
            val hour = when {
                (meridiem == "pm" || meridiemHint(lower) == "pm") && hourRaw < 12 -> hourRaw + 12
                meridiem == "am" && hourRaw == 12 -> 0
                else -> hourRaw % 24
            }
            return NativeAction.Alarm(hour, minute)
        }
        // Word-number clock times: "saat baje", "seven am", "saade sath", "sawa aath".
        val tokens = lower.replace(Regex("[^\\p{L}\\p{N}\\s]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }
        var minute = 0
        var hourRaw: Int? = null
        val sawa = tokens.contains("sawa") || tokens.contains("سوا")
        val saade = tokens.contains("saade") || tokens.contains("sade") || tokens.contains("sadhe") || tokens.contains("half") || tokens.contains("ساڑھے")
        val paune = tokens.contains("paune") || tokens.contains("pone") || tokens.contains("پونے")
        for (token in tokens) {
            val value = wordNumbers[token] ?: continue
            if (value in 1..12) { hourRaw = value; break }
        }
        if (hourRaw == null) return null
        when {
            sawa -> minute = 15
            saade -> minute = 30
            paune -> { minute = 45; hourRaw = if (hourRaw == 1) 12 else hourRaw - 1 }
        }
        if (!sawa && !saade && !paune) {
            // Bare word number only counts as a clock time with a time marker nearby —
            // "do minute" must never become a 2 o'clock alarm.
            val marked = lower.contains("baje") || lower.contains("bajay") || lower.contains("am") || lower.contains("pm") ||
                lower.contains("oclock") || lower.contains("o'clock") || lower.contains("بجے") || meridiemHint(lower) != null
            if (!marked) return null
        }
        val hint = meridiemHint(lower)
        val hour = when {
            (hint == "pm" || lower.contains("pm")) && hourRaw < 12 -> hourRaw + 12
            (hint == "am" || lower.contains("am")) && hourRaw == 12 -> 0
            else -> hourRaw % 24
        }
        return NativeAction.Alarm(hour, minute)
    }

    private fun isAlarmCancel(lower: String): Boolean {
        val mentionsAlarm = alarmWords.any { lower.contains(it) }
        val cancels = listOf("stop", "cancel", "band", "rok", "khatam", "off", "delete", "remove", "hata", "بند", "روک", "منسوخ", "ہٹا").any { lower.contains(it) }
        return mentionsAlarm && cancels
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
        is NativeAction.Alarm -> "set an alarm for %d:%02d".format(action.hour, action.minute)
        is NativeAction.Timer -> {
            val mins = action.seconds / 60
            if (mins >= 1 && action.seconds % 60 == 0) "start a $mins minute timer" else "start a ${action.seconds} second timer"
        }
        NativeAction.CancelTimer -> "stop the timer"
        is NativeAction.CancelAlarm -> "turn off the alarm"
        is NativeAction.Share -> "share this on WhatsApp"
    }
}
