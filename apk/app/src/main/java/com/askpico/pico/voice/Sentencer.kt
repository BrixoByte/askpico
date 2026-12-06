package com.askpico.pico.voice

/**
 * Splits streaming text into speakable sentences as they complete.
 * Sentence terminators: . ! ? and Urdu/Arabic ۔ ؟ plus newlines.
 * Pure logic, no Android dependencies — unit tested.
 */
class Sentencer {
    private val buffer = StringBuilder()

    /** Feeds a delta; returns every sentence completed by it. */
    fun feed(delta: String): List<String> {
        buffer.append(delta)
        val out = mutableListOf<String>()
        var start = 0
        for (i in buffer.indices) {
            val c = buffer[i]
            if (c in TERMINATORS) {
                // Skip decimal points and ellipsis dots: a terminator must end alphanumeric content.
                val sentence = buffer.substring(start, i + 1).trim()
                if (sentence.isNotEmpty() && looksLikeSentenceEnd(buffer, i)) {
                    out.add(sentence)
                    start = i + 1
                }
            } else if (c == '\n' && i - start > 1) {
                val sentence = buffer.substring(start, i).trim()
                if (sentence.length >= MIN_SENTENCE_CHARS) {
                    out.add(sentence)
                    start = i + 1
                }
            }
        }
        buffer.delete(0, start)
        return out
    }

    /** Flushes whatever remains when the stream ends. */
    fun flush(): String? {
        val rest = buffer.toString().trim()
        buffer.setLength(0)
        return rest.ifEmpty { null }
    }

    private fun looksLikeSentenceEnd(buffer: CharSequence, index: Int): Boolean {
        val c = buffer[index]
        if (c == '.') {
            // decimal: digit before and after -> not a sentence end
            val before = buffer.getOrNull(index - 1)
            val after = buffer.getOrNull(index + 1)
            if (before?.isDigit() == true && after?.isDigit() == true) return false
            // ellipsis: another dot follows -> wait
            if (after == '.') return false
        }
        return true
    }

    private companion object {
        val TERMINATORS = setOf('.', '!', '?', '۔', '؟')
        const val MIN_SENTENCE_CHARS = 24 // short list lines do not break speech flow
    }
}
