package com.askpico.pico.voice

/**
 * Converts reply markdown into text the TTS can say naturally:
 * strips markdown syntax, code blocks, URLs and emoji. Pure logic — unit tested.
 */
object SpeakableText {
    private val urlRegex = Regex("""https?://\S+|www\.\S+""")
    private val codeBlockRegex = Regex("```[\\s\\S]*?```")
    private val inlineCodeRegex = Regex("`[^`]*`")
    private val markdownRegex = Regex("""[*_#>~]|^\s*[-+]\s""", RegexOption.MULTILINE)
    private val emojiRegex = Regex(
        "[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+|[\\u2600-\\u27BF]|[\\uFE0F]|[\\u2B50]|[\\u203C\\u2049]",
    )
    private val multiSpace = Regex("[ \\t]{2,}")

    fun clean(text: String): String {
        var out = text
        out = codeBlockRegex.replace(out, " ") // code is never read aloud
        out = inlineCodeRegex.replace(out, " ")
        out = out.replace(Regex("!\\[[^]]*]\\([^)]*\\)"), " ") // images first
        out = out.replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1") // links keep their label
        out = urlRegex.replace(out, " ") // bare urls last: they would eat markdown parens
        out = markdownRegex.replace(out, "")
        out = emojiRegex.replace(out, "")
        out = out.replace('–', ',').replace('—', ',')
        out = multiSpace.replace(out, " ")
        return out.lines().joinToString("\n") { it.trim() }.trim()
    }

    /** Language per sentence (spec 5.5): Latin script -> en-US, Arabic script -> ur-PK. Roman Urdu is dropped (M11). */
    fun languageFor(sentence: String): String {
        var arabic = 0
        var latin = 0
        sentence.forEach { char ->
            when (Character.UnicodeScript.of(char.code)) {
                Character.UnicodeScript.ARABIC -> arabic++
                Character.UnicodeScript.LATIN -> latin++
                else -> Unit
            }
        }
        return if (arabic > 0 && arabic >= latin) "ur-PK" else "en-US"
    }
}
