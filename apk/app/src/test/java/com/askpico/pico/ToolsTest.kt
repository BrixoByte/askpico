package com.askpico.pico

import com.askpico.pico.tools.ToolKeywords
import com.askpico.pico.tools.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolKeywordsTest {
    @Test
    fun `qr keyword english`() {
        assertEquals(ToolKeywords.Tool.QR, ToolKeywords.match("make a qr code for example.com"))
    }

    @Test
    fun `qr keyword roman urdu`() {
        assertEquals(ToolKeywords.Tool.QR, ToolKeywords.match("mere liye qr banao"))
    }

    @Test
    fun `compress keyword roman urdu`() {
        assertEquals(ToolKeywords.Tool.COMPRESS, ToolKeywords.match("ye photo compress karo"))
    }

    @Test
    fun `convert keyword`() {
        assertEquals(ToolKeywords.Tool.CONVERT, ToolKeywords.match("convert 5 kg to pounds"))
    }

    @Test
    fun `no match is normal chat`() {
        assertEquals(ToolKeywords.Tool.NONE, ToolKeywords.match("what is the weather in lahore"))
    }

    @Test
    fun `qr payload extraction`() {
        assertEquals("example.com", ToolKeywords.qrPayload("qr for example.com"))
    }
}

class UnitConverterTest {
    @Test
    fun `kg to pounds`() {
        val r = UnitConverter.parse("convert 5 kg to pounds")
        assertNotNull(r)
        assertEquals(11.02, r!!.converted, 0.05)
    }

    @Test
    fun `miles to km`() {
        val r = UnitConverter.parse("10 miles in km")
        assertNotNull(r)
        assertEquals(16.09, r!!.converted, 0.05)
    }

    @Test
    fun `celsius to fahrenheit`() {
        val r = UnitConverter.parse("100 celsius to fahrenheit")
        assertNotNull(r)
        assertEquals(212.0, r!!.converted, 0.1)
    }

    @Test
    fun `mixed families fail`() {
        assertNull(UnitConverter.parse("5 kg to miles"))
    }

    @Test
    fun `not a conversion`() {
        assertNull(UnitConverter.parse("what is a kilogram"))
    }

    @Test
    fun `urdu kilograms to pounds`() {
        val r = UnitConverter.parse("5 کلوگرام پاؤنڈ میں تبدیل کریں")
        assertNotNull(r)
        assertEquals(11.02, r!!.converted, 0.05)
    }

    @Test
    fun `urdu digits conversion parses`() {
        val r = UnitConverter.parse("۵ کلو پاؤنڈ")
        assertNotNull(r)
        assertEquals(11.02, r!!.converted, 0.05)
    }

    @Test
    fun `format is readable`() {
        val r = UnitConverter.parse("1 kg to pounds")!!
        val text = UnitConverter.format(r)
        assertTrue(text.contains("kg"))
        assertTrue(text.contains("pound"))
    }
}

class NativeIntentParserTest {
    @Test
    fun `call with digits parses`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("please call 0300 1234567")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Call)
        assertEquals("03001234567", (a as com.askpico.pico.tools.NativeAction.Call).number)
    }

    @Test
    fun `call without digits is not a native action`() {
        assertNull(com.askpico.pico.tools.NativeIntentParser.parse("call amma"))
    }

    @Test
    fun `alarm parses pm correctly`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("set alarm for 7 pm")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Alarm)
        assertEquals(19, (a as com.askpico.pico.tools.NativeAction.Alarm).hour)
    }

    @Test
    fun `roman urdu alarm parses`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("subah 6:30 ka alarm lagao")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Alarm)
        assertEquals(6, (a as com.askpico.pico.tools.NativeAction.Alarm).hour)
        assertEquals(30, a.minute)
    }

    @Test
    fun `english stop timer parses`() {
        assertEquals(com.askpico.pico.tools.NativeAction.CancelTimer, com.askpico.pico.tools.NativeIntentParser.parse("stop the timer"))
    }

    @Test
    fun `roman urdu cancel timer parses`() {
        assertEquals(com.askpico.pico.tools.NativeAction.CancelTimer, com.askpico.pico.tools.NativeIntentParser.parse("timer band kar do"))
    }

    @Test
    fun `urdu script stop timer parses`() {
        assertEquals(com.askpico.pico.tools.NativeAction.CancelTimer, com.askpico.pico.tools.NativeIntentParser.parse("ٹائمر بند کرو"))
    }

    @Test
    fun `timer minutes parse to seconds`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("5 minute ka timer lagao")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Timer)
        assertEquals(300, (a as com.askpico.pico.tools.NativeAction.Timer).seconds)
    }

    @Test
    fun `urdu script timer parses`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("5 منٹ ٹائمر لگاؤ")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Timer)
        assertEquals(300, (a as com.askpico.pico.tools.NativeAction.Timer).seconds)
    }

    @Test
    fun `urdu digits timer parses`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("۵ منٹ کا ٹائمر لگائیں")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Timer)
        assertEquals(300, (a as com.askpico.pico.tools.NativeAction.Timer).seconds)
    }

    @Test
    fun `misheard lagao as logo still parses when timer word exists`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("5 minute time logo")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Timer)
        assertEquals(300, (a as com.askpico.pico.tools.NativeAction.Timer).seconds)
    }

    @Test
    fun `whatsapp share extracts payload`() {
        val a = com.askpico.pico.tools.NativeIntentParser.parse("whatsapp par bhejo meeting kal hai")
        assertTrue(a is com.askpico.pico.tools.NativeAction.Share)
        assertTrue((a as com.askpico.pico.tools.NativeAction.Share).text.contains("meeting"))
    }

    @Test
    fun `plain chat is not a native action`() {
        assertNull(com.askpico.pico.tools.NativeIntentParser.parse("what is the weather like"))
    }
}

class VoiceTextNormalizerTest {
    @Test
    fun `hello google mishearing becomes hello pico`() {
        assertEquals("Hello Pico", com.askpico.pico.voice.VoiceTextNormalizer.normalize("Hello Google"))
    }

    @Test
    fun `hey google prefix becomes hey pico`() {
        assertEquals("hey pico how are you", com.askpico.pico.voice.VoiceTextNormalizer.normalize("hey google how are you"))
    }

    @Test
    fun `other google text is unchanged`() {
        assertEquals("open google.com", com.askpico.pico.voice.VoiceTextNormalizer.normalize("open google.com"))
    }
}

class TimeDateToolTest {
    private fun fixedClock(): java.util.Calendar {
        // Sunday, 6 December 2026, 18:45 (6:45 PM)
        return java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 6, 18, 45, 0) }
    }

    @Test
    fun `what time is it matches time only`() {
        val parts = com.askpico.pico.tools.TimeDateTool.match("what time is it")
        org.junit.Assert.assertEquals(setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME), parts)
    }

    @Test
    fun `what day is it matches day only`() {
        val parts = com.askpico.pico.tools.TimeDateTool.match("what day is it today")
        org.junit.Assert.assertEquals(setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY), parts)
    }

    @Test
    fun `what is the date matches date only`() {
        val parts = com.askpico.pico.tools.TimeDateTool.match("what is the date")
        org.junit.Assert.assertEquals(setOf(com.askpico.pico.tools.TimeDateTool.Part.DATE), parts)
    }

    @Test
    fun `roman urdu kitne baje matches time`() {
        val parts = com.askpico.pico.tools.TimeDateTool.match("kitne baje hain")
        org.junit.Assert.assertEquals(setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME), parts)
    }

    @Test
    fun `urdu script day question matches`() {
        val parts = com.askpico.pico.tools.TimeDateTool.match("آج کون سا دن ہے")
        org.junit.Assert.assertEquals(setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY), parts)
    }

    @Test
    fun `future event time does not match`() {
        org.junit.Assert.assertNull(com.askpico.pico.tools.TimeDateTool.match("what time does the store open"))
    }

    @Test
    fun `unrelated question does not match`() {
        org.junit.Assert.assertNull(com.askpico.pico.tools.TimeDateTool.match("what is two plus two"))
    }

    @Test
    fun `english time answer is spoken form`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME), fixedClock(), urdu = false)
        org.junit.Assert.assertEquals("It's 6:45 PM.", out)
    }

    @Test
    fun `english day answer never includes date`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY), fixedClock(), urdu = false)
        org.junit.Assert.assertEquals("It's Sunday.", out)
        org.junit.Assert.assertTrue(!out.contains("December"))
    }

    @Test
    fun `english date answer`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(setOf(com.askpico.pico.tools.TimeDateTool.Part.DATE), fixedClock(), urdu = false)
        org.junit.Assert.assertEquals("It's December 6, 2026.", out)
    }

    @Test
    fun `combined question answers all asked parts`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(
            setOf(
                com.askpico.pico.tools.TimeDateTool.Part.TIME,
                com.askpico.pico.tools.TimeDateTool.Part.DAY,
            ),
            fixedClock(),
            urdu = false,
        )
        org.junit.Assert.assertEquals("It's 6:45 PM. It's Sunday.", out)
    }

    @Test
    fun `urdu day answer uses urdu weekday`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY), fixedClock(), urdu = true)
        org.junit.Assert.assertEquals("آج اتوار ہے", out)
    }

    @Test
    fun `urdu time answer uses spoken minutes`() {
        val out = com.askpico.pico.tools.TimeDateTool.answer(setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME), fixedClock(), urdu = true)
        org.junit.Assert.assertEquals("ابھی 6 بج کر 45 منٹ ہیں، شام کا وقت ہے", out)
    }
    @Test
    fun `loose phrasing whats time now matches`() {
        org.junit.Assert.assertEquals(
            setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME),
            com.askpico.pico.tools.TimeDateTool.match("whats time now"),
        )
    }

    @Test
    fun `loose phrasing time batao matches`() {
        org.junit.Assert.assertEquals(
            setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME),
            com.askpico.pico.tools.TimeDateTool.match("time batao"),
        )
    }

    @Test
    fun `pico prefix stripped as filler`() {
        org.junit.Assert.assertEquals(
            setOf(com.askpico.pico.tools.TimeDateTool.Part.TIME),
            com.askpico.pico.tools.TimeDateTool.match("hey pico what is the time please"),
        )
    }

    @Test
    fun `aj kya din matches day`() {
        org.junit.Assert.assertEquals(
            setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY),
            com.askpico.pico.tools.TimeDateTool.match("aj kya din hai"),
        )
    }

    @Test
    fun `what day of the week matches day`() {
        org.junit.Assert.assertEquals(
            setOf(com.askpico.pico.tools.TimeDateTool.Part.DAY),
            com.askpico.pico.tools.TimeDateTool.match("what day of the week is it"),
        )
    }

    @Test
    fun `meeting time question goes to model`() {
        org.junit.Assert.assertNull(com.askpico.pico.tools.TimeDateTool.match("what time is the meeting"))
    }

    @Test
    fun `london time question goes to model`() {
        org.junit.Assert.assertNull(com.askpico.pico.tools.TimeDateTool.match("what time is it in london"))
    }

    @Test
    fun `date plus time combined`() {
        org.junit.Assert.assertEquals(
            setOf(
                com.askpico.pico.tools.TimeDateTool.Part.TIME,
                com.askpico.pico.tools.TimeDateTool.Part.DATE,
            ),
            com.askpico.pico.tools.TimeDateTool.match("what is the time and date"),
        )
    }
    @Test
    fun `roman urdu spelling variants match`() {
        val tool = com.askpico.pico.tools.TimeDateTool
        org.junit.Assert.assertNotNull(tool.match("abhi ka time batao"))
        org.junit.Assert.assertNotNull(tool.match("time batayein"))
        org.junit.Assert.assertNotNull(tool.match("mujhe waqt bataein"))
        org.junit.Assert.assertNotNull(tool.match("abhi ka time bata do"))
        org.junit.Assert.assertNotNull(tool.match("kitne baje hue hain"))
    }

    @Test
    fun `residue strips fillers`() {
        val r = com.askpico.pico.tools.TimeDateTool.residue("hey pico what is the time please")
        org.junit.Assert.assertEquals(listOf("time"), r)
    }
}

class LanguageGuardTest {
    private val guard = com.askpico.pico.tools.LanguageGuard

    @Test
    fun `english in english mode matches`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.MATCH,
            guard.check("what is the weather today", urduSelected = false),
        )
    }

    @Test
    fun `urdu script in english mode is other supported`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.OTHER_SUPPORTED,
            guard.check("آج کیا دن ہے", urduSelected = false),
        )
    }

    @Test
    fun `english in urdu mode is other supported`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.OTHER_SUPPORTED,
            guard.check("what time is it right now", urduSelected = true),
        )
    }

    @Test
    fun `urdu script in urdu mode matches`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.MATCH,
            guard.check("آج کون سا دن ہے", urduSelected = true),
        )
    }

    @Test
    fun `urdu with loanwords in urdu mode still matches`() {
        // Urdu speech with a couple of English loanwords stays majority Arabic script.
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.MATCH,
            guard.check("میرا phone خراب ہے اور internet بھی نہیں چل رہا آج", urduSelected = true),
        )
    }

    @Test
    fun `chinese is unsupported in both modes`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.UNSUPPORTED,
            guard.check("\u4f60\u597d\u73b0\u5728\u51e0\u70b9", urduSelected = false),
        )
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.UNSUPPORTED,
            guard.check("\u4f60\u597d\u73b0\u5728\u51e0\u70b9", urduSelected = true),
        )
    }

    @Test
    fun `russian is unsupported`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.UNSUPPORTED,
            guard.check("который сейчас час", urduSelected = false),
        )
    }

    @Test
    fun `korean is unsupported`() {
        org.junit.Assert.assertEquals(
            com.askpico.pico.tools.LanguageGuard.Verdict.UNSUPPORTED,
            guard.check("지금 몇 시예요", urduSelected = false),
        )
    }
}
