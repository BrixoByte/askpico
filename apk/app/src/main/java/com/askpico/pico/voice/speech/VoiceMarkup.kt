package com.askpico.pico.voice.speech

/**
 * Layer 1 — voice tags written by the model. Paired tags shape the text they wrap; single-point
 * tags fire events. Parsing is tolerant: unknown or malformed tags are dropped silently, an
 * unclosed style ends with its sentence, and a new opening tag replaces the previous style.
 * Tags never reach speech or the chat transcript.
 */
object VoiceMarkup {
    enum class Style { NORMAL, WHISPER, EXCITED, SAD, SOFT, SERIOUS }

    sealed interface Event {
        object Breath : Event
        object Sigh : Event
        object Laugh : Event
        data class Pause(val ms: Int) : Event
    }

    /** A run of text with one style, plus the events that happen right before it. */
    data class Piece(val text: String, val style: Style = Style.NORMAL, val before: List<Event> = emptyList())

    private val styles = mapOf(
        "whisper" to Style.WHISPER, "excited" to Style.EXCITED, "sad" to Style.SAD,
        "soft" to Style.SOFT, "serious" to Style.SERIOUS,
    )

    // Matches [tag], [/tag], [pause:600] and malformed openings like "[whisper" — but not "[1]".
    private val tagRegex = Regex("""\[/?[A-Za-z]+(?::\s*\d{1,5})?]?""")

    fun parse(text: String): List<Piece> {
        val pieces = mutableListOf<Piece>()
        var style = Style.NORMAL
        var events = mutableListOf<Event>()
        var cursor = 0

        fun emit(chunk: String) {
            if (chunk.isBlank() && events.isEmpty()) return
            pieces.add(Piece(chunk.trim(), style, events.toList()))
            events = mutableListOf()
        }

        for (match in tagRegex.findAll(text)) {
            emit(text.substring(cursor, match.range.first))
            cursor = match.range.last + 1
            val raw = match.value.trim('[', ']')
            val closing = raw.startsWith("/")
            val name = raw.removePrefix("/").substringBefore(':').lowercase()
            when {
                name in styles.keys -> {
                    val target = styles.getValue(name)
                    style = if (closing) { if (style == target) Style.NORMAL else style } else target
                }
                closing -> Unit
                name == "breath" -> events.add(Event.Breath)
                name == "sigh" -> events.add(Event.Sigh)
                name == "laugh" -> events.add(Event.Laugh)
                name == "pause" -> raw.substringAfter(':', "").trim().toIntOrNull()
                    ?.let { events.add(Event.Pause(it.coerceIn(0, 3000))) }
            }
        }
        emit(text.substring(cursor))
        return pieces
    }

    /** Text with every tag removed — used for the chat transcript so tags are never shown. */
    fun strip(text: String): String = tagRegex.replace(text, "").replace(Regex("[ \\t]{2,}"), " ").trim()
}
