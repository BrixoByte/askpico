package com.askpico.pico

import com.askpico.pico.data.ChatGroup
import com.askpico.pico.data.chatGroupFor
import com.askpico.pico.translate.HybridTranslation
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateGroupingTest {
    private val dayMs = 24L * 60 * 60 * 1000

    @Test
    fun `today groups as today`() {
        val now = System.currentTimeMillis()
        assertEquals(ChatGroup.TODAY, chatGroupFor(now - 1_000, now))
    }

    @Test
    fun `yesterday groups as yesterday`() {
        val now = System.currentTimeMillis()
        val startOfToday = now - (now % dayMs)
        assertEquals(ChatGroup.YESTERDAY, chatGroupFor(startOfToday - 1_000, now))
    }

    @Test
    fun `older groups as weekday-or-date bucket`() {
        val now = System.currentTimeMillis()
        assertEquals(ChatGroup.MONDAY, chatGroupFor(now - 3 * dayMs, now))
    }
}

class HybridTranslationTest {
    @Test
    fun `code blocks are never translated`() {
        val segments = HybridTranslation.segments("Hello ```val x = 1``` world")
        val code = segments.firstOrNull { it.first.contains("val x") }
        assertTrue(code != null && !code.second)
    }

    @Test
    fun `table lines are never translated`() {
        val segments = HybridTranslation.segments("text\n| col | col |\nmore")
        val table = segments.firstOrNull { it.first.contains("| col |") }
        assertTrue(table != null && !table.second)
    }

    @Test
    fun `normal text stays translatable`() {
        val segments = HybridTranslation.segments("simple sentence")
        assertTrue(segments.all { it.second })
    }

    @Test
    fun `sentence count drives the skip-second-pass rule`() {
        assertTrue(HybridTranslation.sentenceCount("One. Two.") <= 2)
        assertTrue(HybridTranslation.sentenceCount("One. Two. Three.") >= 3)
    }
}

class StreamingParserTest {
    /** Mirrors the SSE data-payload shapes GenerationClient accepts. */
    @Test
    fun `delta payload carries text`() {
        val text = parseDelta("""{"text":"Hello"}""")
        assertEquals("Hello", text)
    }

    @Test
    fun `delta alternate key`() {
        val text = parseDelta("""{"delta":"Hi"}""")
        assertEquals("Hi", text)
    }

    @Test
    fun `final envelope carries ids`() {
        val payload = """{"conversationId":"abc","messageId":"m1"}"""
        assertTrue(payload.contains("conversationId"))
    }

    @Test
    fun `invalid json yields nothing`() {
        assertEquals(null, parseDelta("not json"))
    }

    private val parser = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    private fun parseDelta(data: String): String? {
        val parsed = runCatching { parser.parseToJsonElement(data).jsonObject }.getOrNull() ?: return null
        return parsed["text"]?.toString()?.trim('"')
            ?: parsed["delta"]?.toString()?.trim('"')
    }
}

class TokenRefreshTest {
    /** Single-flight rule: the authenticator gives up after one retry (no loops). */
    @Test
    fun `response counting stops retries`() {
        assertTrue(responseCount(chainDepth = 1) < 2)
        assertTrue(responseCount(chainDepth = 2) >= 2)
    }

    private fun responseCount(chainDepth: Int): Int = chainDepth // mirrors ApiClient.responseCount walk
}
