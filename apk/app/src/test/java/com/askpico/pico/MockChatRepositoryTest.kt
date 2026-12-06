package com.askpico.pico

import com.askpico.pico.data.StreamEvent
import com.askpico.pico.data.mock.MockChatRepository
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockChatRepositoryTest {
    @Test
    fun `new voice turn persists user message and reply in history`() = runTest {
        val repo = MockChatRepository()
        val initialCount = repo.conversations.value.size

        val events = repo.streamTurn(null, "hello from voice", voice = true, newChat = true).toList()

        assertEquals(initialCount + 1, repo.conversations.value.size)
        val conversation = repo.conversations.value.first()
        val done = events.filterIsInstance<StreamEvent.Done>().single()
        assertEquals(done.conversationId, conversation.id)
        assertEquals("hello from voice", conversation.title)
        assertEquals(listOf(true, false), conversation.messages.map { it.fromUser })
        assertEquals("hello from voice", conversation.messages[0].text)
        assertTrue(conversation.messages[0].fromVoice)
        assertTrue(conversation.messages[1].text.startsWith("Ye ek sample jawab hai."))
        assertTrue(conversation.unread)
    }

    @Test
    fun `follow up voice turn appends to existing conversation`() = runTest {
        val repo = MockChatRepository()
        val first = repo.streamTurn(null, "first question", voice = true, newChat = true).toList()
            .filterIsInstance<StreamEvent.Done>().single()
        val before = repo.conversations.value.first().messages.size

        repo.streamTurn(first.conversationId, "second question", voice = true).toList()

        val conversation = repo.conversations.value.first()
        assertEquals(first.conversationId, conversation.id)
        assertEquals(before + 2, conversation.messages.size)
        assertEquals("second question", conversation.messages[before].text)
    }
}
