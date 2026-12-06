package com.askpico.pico.data.mock

import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.ChatGroup
import com.askpico.pico.data.ChatRepository
import com.askpico.pico.data.Conversation
import com.askpico.pico.data.ChatDirection
import com.askpico.pico.data.Message
import com.askpico.pico.data.RichSection
import com.askpico.pico.data.StreamEvent
import com.askpico.pico.data.directionForLanguage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow

/** Offline fake chat store with realistic sample data. */
class MockChatRepository : ChatRepository {
    private val _conversations = MutableStateFlow(sampleConversations())
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()
    private val _offline = MutableStateFlow(false)
    override val offline: StateFlow<Boolean> = _offline.asStateFlow()

    override suspend fun refresh() = Unit

    override suspend fun loadMessages(conversationId: String): List<Message> =
        _conversations.value.firstOrNull { it.id == conversationId }?.messages ?: emptyList()

    override suspend fun deleteConversation(id: String): Boolean {
        _conversations.value = _conversations.value.filterNot { it.id == id }
        return true
    }

    override suspend fun renameConversation(id: String, title: String): Boolean {
        _conversations.value = _conversations.value.map { if (it.id == id) it.copy(title = title) else it }
        return true
    }

    override suspend fun clearConversations(): Boolean {
        _conversations.value = emptyList()
        return true
    }

    override fun createLocal(title: String, preview: String, language: AppLanguage): Conversation {
        val now = System.currentTimeMillis()
        val chat = Conversation(
            id = now.toString(),
            title = title,
            preview = preview,
            time = formatTime(now),
            group = ChatGroup.TODAY,
            direction = directionForLanguage(language),
            updatedAt = now,
        )
        _conversations.value = listOf(chat) + _conversations.value
        return chat
    }

    override fun appendLocalMessage(conversationId: String, message: Message) {
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) {
                it.copy(
                    messages = it.messages + message,
                    preview = message.text.take(48),
                    time = message.time,
                    unread = if (message.fromUser) it.unread else true,
                    updatedAt = message.createdAt,
                )
            } else it
        }
    }

    override fun ensureConversation(id: String?, title: String, language: AppLanguage): Conversation {
        id?.let { existing -> _conversations.value.firstOrNull { it.id == existing } }?.let { return it }
        return createLocal(title, "", language)
    }

    override fun markRead(id: String) {
        _conversations.value = _conversations.value.map { if (it.id == id) it.copy(unread = false) else it }
    }

    /** Fake streaming: emits a sample reply sentence by sentence and persists the turn locally. */
    override fun streamTurn(conversationId: String?, text: String, voice: Boolean, newChat: Boolean, voiceLanguage: String?): Flow<StreamEvent> = flow {
        val reply = "Ye ek sample jawab hai. Backend connect hone par asli jawab yahan aayega. Tab tak app ka flow test karein."
        val sentences = listOf(
            "Ye ek sample jawab hai.",
            "Backend connect hone par asli jawab yahan aayega.",
            "Tab tak app ka flow test karein.",
        )
        val startedAt = System.currentTimeMillis()
        val conversation = ensureConversation(conversationId, text.take(28), languageForText(text))
        val time = formatTime(startedAt)
        appendLocalMessage(
            conversation.id,
            Message(fromUser = true, text = text, time = time, createdAt = startedAt, fromVoice = voice),
        )
        sentences.forEach { sentence ->
            delay(500)
            emit(StreamEvent.SentenceReady(sentence))
            emit(StreamEvent.TextDelta("$sentence "))
        }
        val finishedAt = System.currentTimeMillis()
        appendLocalMessage(
            conversation.id,
            Message(fromUser = false, text = reply, time = formatTime(finishedAt), createdAt = finishedAt),
        )
        emit(StreamEvent.Done(reply, conversation.id, "local-" + finishedAt))
    }

    private fun languageForText(text: String): AppLanguage =
        if (text.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC }) AppLanguage.URDU else AppLanguage.ENGLISH

    private fun formatTime(epochMillis: Long): String =
        SimpleDateFormat("h:mm a", Locale.US).format(Date(epochMillis))

    /** Random sample photos (Lorem Picsum). Needs internet; a grey box shows until they load. */
    private fun photo(seed: String) = "https://picsum.photos/seed/pico-$seed/240/192"

    private fun sampleConversations() = listOf(
        Conversation(
            id = "1", title = "Trip plan", preview = "Here's a perfect trip plan...", time = "7:45 PM",
            group = ChatGroup.TODAY, unread = true,
            messages = listOf(
                Message(fromUser = true, text = "I need a 3-day Lahore trip plan", time = "7:45 PM", fromVoice = true),
                Message(
                    fromUser = false,
                    text = "Here's your 3-day\nLahore trip plan:",
                    time = "7:46 PM",
                    sections = listOf(
                        RichSection("Day 1 – Explore the Heritage", listOf("Badshahi Mosque", "Lahore Fort", "Shahi Hammam"), photo("day1")),
                        RichSection("Day 2 – Discover the City", listOf("Minar-e-Pakistan", "Walled City Food Street", "Anarkali Bazaar"), photo("day2")),
                        RichSection("Day 3 – Relax & Enjoy", listOf("Tomb of Jahangir", "Lahore Zoo", "Packages Mall"), photo("day3")),
                    ),
                    tip = "Use public transport or ride apps for easy travel around Lahore.",
                ),
            ),
        ),
        Conversation(id = "2", title = "Study schedule", preview = "Your study schedule is ready.", time = "5:20 PM", group = ChatGroup.TODAY),
        Conversation(id = "3", title = "Exam prep", preview = "Let's prepare for your exam.", time = "3:12 PM", group = ChatGroup.TODAY),
        Conversation(
            id = "4", title = "Urdu letter", preview = "درخواست کا مسودہ تیار ہے", time = "1:30 PM", group = ChatGroup.TODAY, direction = ChatDirection.RTL,
            messages = listOf(
                Message(fromUser = true, text = "میرے لیے ایک مختصر اردو خط لکھیں", time = "1:30 PM", fromVoice = true),
                Message(fromUser = false, text = "یہ رہا آپ کا اردو خط:", time = "1:31 PM", tip = "لفظوں کی ترتیب اور اوقات صحیح سمت میں رہنے چاہییں۔"),
            ),
        ),
        Conversation(id = "5", title = "Game strategy", preview = "Here are some strategies...", time = "9:14 PM", group = ChatGroup.YESTERDAY),
        Conversation(id = "6", title = "Project ideas", preview = "Here are some cool project...", time = "2:40 PM", group = ChatGroup.MONDAY),
    )
}
