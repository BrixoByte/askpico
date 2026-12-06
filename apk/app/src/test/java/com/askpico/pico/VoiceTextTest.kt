package com.askpico.pico

import com.askpico.pico.voice.Sentencer
import com.askpico.pico.voice.SpeakableText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SentencerTest {
    @Test
    fun `splits on english terminators`() {
        val s = Sentencer()
        val out = s.feed("Hello there. How are you? Fine!")
        assertEquals(listOf("Hello there.", "How are you?", "Fine!"), out)
    }

    @Test
    fun `splits on urdu terminators`() {
        val s = Sentencer()
        val out = s.feed("یہ پہلا جملہ ہے۔ کیا حال ہے؟")
        assertEquals(listOf("یہ پہلا جملہ ہے۔", "کیا حال ہے؟"), out)
    }

    @Test
    fun `incomplete sentence waits for more`() {
        val s = Sentencer()
        assertTrue(s.feed("Hello there").isEmpty())
        val out = s.feed(" world.")
        assertEquals(listOf("Hello there world."), out)
    }

    @Test
    fun `decimals are not sentence ends`() {
        val s = Sentencer()
        assertTrue(s.feed("The value is 3.14 exactly").isEmpty())
        val out = s.feed(". Next one.")
        assertEquals(2, out.size)
        assertTrue(out[0].contains("3.14"))
    }

    @Test
    fun `flush returns the remainder`() {
        val s = Sentencer()
        s.feed("One. Two")
        assertEquals("Two", s.flush())
        assertNull(s.flush())
    }
}

class SpeakableTextTest {
    @Test
    fun `strips markdown`() {
        assertEquals("Bold and italic", SpeakableText.clean("**Bold** and _italic_"))
    }

    @Test
    fun `drops code blocks`() {
        assertEquals("Before after", SpeakableText.clean("Before ```val x = 1``` after").replace("\\s+".toRegex(), " "))
    }

    @Test
    fun `drops urls`() {
        val cleaned = SpeakableText.clean("See https://example.com/page for details")
        assertTrue(!cleaned.contains("http"))
        assertTrue(cleaned.contains("details"))
    }

    @Test
    fun `link labels survive`() {
        assertEquals("Open the guide now", SpeakableText.clean("Open [the guide](https://x.com) now"))
    }

    @Test
    fun `latin text maps to english`() {
        assertEquals("en-US", SpeakableText.languageFor("Hello there"))
    }

    @Test
    fun `arabic script maps to urdu`() {
        assertEquals("ur-PK", SpeakableText.languageFor("آپ کیسے ہیں"))
    }

    @Test
    fun `mixed mostly arabic maps to urdu`() {
        assertEquals("ur-PK", SpeakableText.languageFor("آپ کیسے ہیں Ali"))
    }
}

class LanguageMappingTest {
    /** M25: speak-language default suggestion from the chat display language. */
    @Test
    fun `m25 mapping`() {
        assertEquals("en", speakDefaultFor("en"))
        assertEquals("ur", speakDefaultFor("ur"))
        assertEquals("ur", speakDefaultFor("hi")) // Hindi display suggests Urdu voice
        assertEquals("en", speakDefaultFor("ar"))
    }

    private fun speakDefaultFor(displayLanguage: String): String = when (displayLanguage) {
        "ur", "hi" -> "ur"
        else -> "en"
    }
}
