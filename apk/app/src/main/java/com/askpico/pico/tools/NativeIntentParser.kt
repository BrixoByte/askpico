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
    data class Share(val text: String) : NativeAction
}

object NativeIntentParser {
    private val callWords = listOf("call karo", "call lagao", "ko call", "call", "dial", "phone karo")
    private val alarmWords = listOf("alarm lagao", "alarm set", "set alarm", "alarm", "uthana")
    private val timerWords = listOf("timer lagao", "timer set", "set timer", "timer", "time", "ٹائمر")
    private val shareWords = listOf("whatsapp", "share karo", "share", "bhejo", "forward karo")

    private val phoneRegex = Regex("""\+?\d[\d\s\-()]{5,}\d""")
    private val timeRegex = Regex("""(\d{1,2})(?:[.:](\d{2}))?\s*(am|pm|baje|bajay)?""")
    private val durationRegex = Regex("""(\d+)\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?|ghanta|ghantay|minit|sekand|منٹ|سیکنڈ|گھنٹہ|گھنٹے)""")

    fun parse(text: String): NativeAction? {
        val normalized = normalizeDigits(text)
        val lower = normalized.lowercase()
        return when {
            isTimerCancel(lower) -> NativeAction.CancelTimer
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

    private fun parseAlarm(lower: String): NativeAction.Alarm? {
        // Skip the duration-shaped matches ("5 minute"): alarms are clock times.
        val matches = timeRegex.findAll(lower).filter { it.value.isNotBlank() && !durationRegex.containsMatchIn(it.value) }.toList()
        for (match in matches) {
            val hourRaw = match.groupValues[1].toIntOrNull() ?: continue
            if (hourRaw == 0 || hourRaw > 24) continue
            val minute = match.groupValues[2].toIntOrNull() ?: 0
            if (minute > 59) continue
            val meridiem = match.groupValues[3]
            val hour = when {
                meridiem == "pm" && hourRaw < 12 -> hourRaw + 12
                meridiem == "am" && hourRaw == 12 -> 0
                else -> hourRaw % 24
            }
            return NativeAction.Alarm(hour, minute)
        }
        return null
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
        is NativeAction.Share -> "share this on WhatsApp"
    }
}
