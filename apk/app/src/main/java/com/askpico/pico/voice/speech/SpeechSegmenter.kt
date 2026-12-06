package com.askpico.pico.voice.speech

import com.askpico.pico.voice.speech.VoiceMarkup.Event
import com.askpico.pico.voice.speech.VoiceMarkup.Piece
import com.askpico.pico.voice.speech.VoiceMarkup.Style

/**
 * Layer 3 — splits normalized pieces into speech chunks.
 * The first chunk of a reply is kept short so audio starts fast; later chunks are longer.
 * Chunks never cross a style boundary, and an event (breath, sigh, pause) always starts its
 * own chunk so it lands on the timeline exactly where the tag was written.
 */
object SpeechSegmenter {
    const val FIRST_MAX = 90
    const val NORMAL_TARGET = 135
    const val NORMAL_MAX = 150

    /** One playable unit. Empty text means an event-only chunk (breath, sigh, pause). */
    data class Chunk(
        val text: String,
        val style: Style,
        val events: List<Event>,
        val pauseAfterMs: Int,
    )

    fun plan(pieces: List<Piece>, firstOfTurn: Boolean): List<Chunk> {
        val chunks = mutableListOf<Chunk>()
        var limit = if (firstOfTurn) FIRST_MAX else NORMAL_TARGET
        var buffer = StringBuilder()
        var bufferStyle = Style.NORMAL

        fun flush() {
            if (buffer.isEmpty()) return
            val text = buffer.toString().trim()
            chunks.add(Chunk(text, bufferStyle, emptyList(), pauseAfter(text)))
            buffer = StringBuilder()
            limit = NORMAL_TARGET
        }

        for (piece in pieces) {
            if (piece.before.isNotEmpty()) {
                flush()
                piece.before.forEach { chunks.add(Chunk("", piece.style, listOf(it), 0)) }
            }
            for (part in splitLong(piece.text)) {
                if (part.isBlank()) continue
                if (buffer.isNotEmpty() && (piece.style != bufferStyle || buffer.length + 1 + part.length > limit)) flush()
                if (buffer.isNotEmpty()) buffer.append(' ') else bufferStyle = piece.style
                buffer.append(part)
                if (buffer.length >= limit) flush()
            }
        }
        flush()
        return chunks
    }

    /** Long sentences are cut only at commas or spaces, never mid-word. */
    private fun splitLong(text: String): List<String> {
        if (text.length <= NORMAL_MAX) return listOf(text)
        val out = mutableListOf<String>()
        var rest = text
        while (rest.length > NORMAL_MAX) {
            val window = rest.substring(0, NORMAL_TARGET)
            val cut = window.lastIndexOf(", ").takeIf { it > 40 }?.plus(1)
                ?: window.lastIndexOf(' ').takeIf { it > 40 }
                ?: NORMAL_TARGET
            out.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) out.add(rest)
        return out
    }

    /** Layer 6 — pause after a chunk follows its terminal punctuation. */
    fun pauseAfter(text: String): Int = when {
        text.endsWith("?") -> SpeechStyle.PAUSE_QUESTION_MS
        text.endsWith(".") || text.endsWith("!") -> SpeechStyle.PAUSE_FULL_STOP_MS
        text.endsWith(":") || text.endsWith(";") -> SpeechStyle.PAUSE_COMMA_MS
        else -> 0
    }
}
