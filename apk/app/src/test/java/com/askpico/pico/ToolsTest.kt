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
