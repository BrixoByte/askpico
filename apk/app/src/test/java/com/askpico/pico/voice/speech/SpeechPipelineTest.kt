package com.askpico.pico.voice.speech

import com.askpico.pico.voice.speech.VoiceMarkup.Event
import com.askpico.pico.voice.speech.VoiceMarkup.Style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SpeechPipelineTest {

    // ---- Layer 1: tags ----

    @Test
    fun pairedTagShapesOnlyItsText() {
        val pieces = VoiceMarkup.parse("[whisper]secret[/whisper] hello there")
        assertEquals(listOf("secret", "hello there"), pieces.map { it.text })
        assertEquals(listOf(Style.WHISPER, Style.NORMAL), pieces.map { it.style })
    }

    @Test
    fun unknownAndMalformedTagsNeverReachSpeech() {
        val pieces = VoiceMarkup.parse("hi [foo] there [whisper oops [/sad]")
        assertTrue(pieces.none { it.text.contains("[") || it.text.contains("]") })
        assertTrue(pieces.none { it.text.contains("foo") })
    }

    @Test
    fun pauseAndBreathAttachToNextText() {
        val pieces = VoiceMarkup.parse("one[pause:600]two[breath] three")
        assertEquals(listOf("one", "two", "three"), pieces.map { it.text })
        assertEquals(listOf(Event.Pause(600)), pieces[1].before)
        assertEquals(listOf(Event.Breath), pieces[2].before)
    }

    @Test
    fun citationLikeBracketsAreKept() {
        assertEquals("Hi there [1] ok", VoiceMarkup.strip("Hi [whisper]there[/whisper] [1] ok"))
    }

    // ---- Layer 2: normalization ----

    @Test
    fun englishReadsNumbersPercentAndCurrency() {
        assertEquals("two thousand twenty-six", SpeechNormalizer.numberWords("2026"))
        assertTrue(SpeechNormalizer.normalize("I have 10% off", false).contains("ten percent"))
        assertTrue(SpeechNormalizer.normalize("Rs 1,299 only", false).contains("one thousand two hundred and ninety-nine rupees"))
        assertTrue(SpeechNormalizer.normalize("it is 5:30 PM", false).contains("five thirty PM"))
        assertTrue(SpeechNormalizer.normalize("the value is 2.5", false).contains("two point five"))
    }

    @Test
    fun acronymsAndSymbolsAreSpokenPerLanguage() {
        assertTrue(SpeechNormalizer.normalize("API docs", false).contains("A P I"))
        assertTrue(SpeechNormalizer.normalize("API docs", true).contains("aye pee aye"))
        assertEquals("tum aur main", SpeechNormalizer.normalize("tum & main", true))
    }

    @Test
    fun urlsAreReplacedNotRead() {
        val out = SpeechNormalizer.normalize("Visit https://example.com now", false)
        assertFalse(out.contains("https"))
        assertTrue(out.contains("a link is shared"))
    }

    @Test
    fun urduKeepsDigitsForTheEngine() {
        assertEquals("10 fi sadi", SpeechNormalizer.normalize("10%", true))
        assertTrue(SpeechNormalizer.normalize("5 baje", true).contains("5"))
    }

    // ---- Layer 3: segmentation ----

    @Test
    fun firstChunkStaysShortAndSentencesAreNotCut() {
        val first = "This is the first sentence and it has about fifty characters."
        val second = "This is the second sentence which is also about fifty characters."
        val chunks = SpeechSegmenter.plan(
            listOf(VoiceMarkup.Piece(first), VoiceMarkup.Piece(second)),
            firstOfTurn = true,
        )
        assertEquals(first, chunks[0].text)
        assertEquals(second, chunks[1].text)
    }

    @Test
    fun styleBoundaryStartsNewChunk() {
        val chunks = SpeechSegmenter.plan(
            listOf(VoiceMarkup.Piece("quiet", Style.WHISPER), VoiceMarkup.Piece("normal", Style.NORMAL)),
            firstOfTurn = false,
        )
        assertEquals(2, chunks.size)
        assertEquals(Style.WHISPER, chunks[0].style)
    }

    @Test
    fun eventGetsItsOwnChunk() {
        val chunks = SpeechSegmenter.plan(listOf(VoiceMarkup.Piece("Hello.", before = listOf(Event.Breath))), firstOfTurn = false)
        assertEquals("", chunks[0].text)
        assertEquals(listOf(Event.Breath), chunks[0].events)
        assertEquals("Hello.", chunks[1].text)
    }

    @Test
    fun pauseFollowsTerminalPunctuation() {
        assertEquals(SpeechStyle.PAUSE_QUESTION_MS, SpeechSegmenter.pauseAfter("Are you there?"))
        assertEquals(SpeechStyle.PAUSE_FULL_STOP_MS, SpeechSegmenter.pauseAfter("Yes."))
    }

    // ---- Layer 7: audio ----

    @Test
    fun readsSixteenBitMonoWavAndResamples() {
        val samples = ShortArray(1600) { (it * 10).toShort() }
        val wav = wav(16_000, samples)
        val pcm = AudioFx.readWav(wav)!!
        assertEquals(16_000, pcm.rate)
        assertEquals(1600, pcm.samples.size)
        val up = AudioFx.resample(pcm, 24_000)
        assertEquals(2400, up.samples.size)
        assertEquals(24_000, up.rate)
    }

    @Test
    fun breathIsSoftAndDeterministic() {
        val a = AudioFx.breath(24_000, 0)
        val b = AudioFx.breath(24_000, 0)
        assertTrue(a.contentEquals(b))
        assertTrue(a.maxOf { kotlin.math.abs(it.toInt()) } < 32767 / 5)
    }

    private fun wav(rate: Int, samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + dataSize).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(dataSize)
        samples.forEach { buf.putShort(it) }
        return buf.array()
    }
}
