package com.askpico.pico.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Events emitted while a generation streams in. */
sealed interface StreamEvent {
    /** A full sentence completed; voice mode speaks these immediately. */
    data class SentenceReady(val sentence: String) : StreamEvent
    data class TextDelta(val text: String) : StreamEvent
    data class Done(val fullText: String, val conversationId: String?, val messageId: String?) : StreamEvent
    data class Error(val code: StreamError) : StreamEvent
}

enum class StreamError { NETWORK, SERVER, CANCELLED, UNKNOWN }

/** UI-facing chat operations. Implemented by MockChatRepository or RemoteChatRepository. */
interface ChatRepository {
    val conversations: StateFlow<List<Conversation>>
    /** True while the server copy could not be reached and cached/local data is showing. */
    val offline: StateFlow<Boolean>

    suspend fun refresh()
    suspend fun loadMessages(conversationId: String): List<Message>
    suspend fun deleteConversation(id: String): Boolean
    suspend fun renameConversation(id: String, title: String): Boolean
    suspend fun clearConversations(): Boolean
    fun createLocal(title: String, preview: String, language: AppLanguage): Conversation

    /** Marks a conversation read; the Chat tab badge counts the rest. */
    fun markRead(id: String)

    /** Appends a locally produced message (offline tool results) to a transcript. */
    fun appendLocalMessage(conversationId: String, message: Message)

    /** Creates a conversation locally and returns it (first voice turn / tool result). */
    fun ensureConversation(id: String?, title: String, language: AppLanguage): Conversation

    /**
     * Sends one turn and streams the reply. [voice] sets requestType="voice" (spec O5,
     * TODO(backend): confirm the backend accepts this flag).
     * Pass conversationId=null with [newChat]=true to create a fresh conversation.
     */
    fun streamTurn(conversationId: String?, text: String, voice: Boolean, newChat: Boolean = false, voiceLanguage: String? = null): Flow<StreamEvent>
}
