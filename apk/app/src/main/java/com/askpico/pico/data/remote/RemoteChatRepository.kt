package com.askpico.pico.data.remote

import android.content.Context
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.ChatDirection
import com.askpico.pico.data.ChatGroup
import com.askpico.pico.data.ChatRepository
import com.askpico.pico.data.Conversation
import com.askpico.pico.data.Message
import com.askpico.pico.data.StreamError
import com.askpico.pico.data.StreamEvent
import com.askpico.pico.data.chatGroupFor
import com.askpico.pico.data.directionForLanguage
import com.askpico.pico.data.local.CachedConversation
import com.askpico.pico.data.local.CachedMessage
import com.askpico.pico.data.local.ChatCache
import com.askpico.pico.data.local.ChatCachePolicy
import com.askpico.pico.data.net.ApiRoutes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Backend chat implementation: conversation list, transcripts, rename/delete,
 * streaming voice turns, and a Room cache for the offline banner.
 * Message text is never logged.
 */
class RemoteChatRepository(
    baseUrl: String,
    http: OkHttpClient,
    context: Context?,
    private val scope: CoroutineScope,
    cachePolicy: ChatCachePolicy? = null,
    private val autoRefresh: Boolean = true,
    debugLog: (String) -> Unit = {},
) : ChatRepository {
    private val json = "application/json; charset=utf-8".toMediaType()
    private val baseUrl = baseUrl
    private val http = http
    private val cache = cachePolicy ?: ChatCache(checkNotNull(context), enabled = true)
    private val generation = GenerationClient(baseUrl, http, debugLog)

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()
    private val _offline = MutableStateFlow(false)
    override val offline: StateFlow<Boolean> = _offline.asStateFlow()

    /** Server messages for the open transcript, keyed by conversation id. */
    private val transcripts = MutableStateFlow<Map<String, List<Message>>>(emptyMap())

    init {
        // Show cached conversations immediately; refresh replaces them when the network answers.
        if (autoRefresh) scope.launch(Dispatchers.IO) {
            cache.dao?.conversations()?.takeIf { it.isNotEmpty() }?.let { cached ->
                _conversations.value = cached.map { it.toModel() }
                _offline.value = true
            }
            refresh()
        }
    }

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        // VERIFIED: GET /api/convos answers a cursor page; the first page only needs limit.
        val request = Request.Builder().url(baseUrl + ApiRoutes.CONVOS + "?limit=50").get().build()
        val result = runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching false
                val body = response.body?.string() ?: return@runCatching false
                val parsed = apiJson.parseToJsonElement(body)
                val array = runCatching {
                    parsed.jsonObject["conversations"]?.jsonArray
                }.getOrNull() ?: runCatching { parsed.jsonArray }.getOrNull() ?: return@runCatching false
                val models = array.mapNotNull { element ->
                    runCatching {
                        val obj = element.jsonObject
                        val id = obj["conversationId"]?.jsonPrimitive?.content ?: return@runCatching null
                        val updated = parseTime(obj["updatedAt"]?.jsonPrimitive?.content)
                        val title = obj["title"]?.jsonPrimitive?.content?.ifBlank { null } ?: "Chat"
                        val responseAt = parseTimeOrNull(obj["lastResponseAt"]?.jsonPrimitive?.content)
                        val seenAt = parseTimeOrNull(obj["lastSeenAt"]?.jsonPrimitive?.content)
                        val markedUnread = obj["isMarkedUnread"]?.jsonPrimitive?.booleanOrNull == true
                        val unread = markedUnread || (responseAt != null && (seenAt == null || responseAt > seenAt))
                        CachedConversation(
                            id = id,
                            title = title,
                            preview = "",
                            time = formatTime(updated),
                            updatedAt = updated,
                            direction = ChatDirection.LTR.name,
                            unread = unread,
                        )
                    }.getOrNull()
                }
                cache.dao?.putConversations(models)
                mergeList(models.map { it.toModel() })
                _offline.value = false
                true
            }
        }.getOrDefault(false)
        if (!result) {
            // Network failure: cached copy stays visible with the offline banner.
            _offline.value = true
        }
    }

    /** Keeps locally stored direction/messages/unread when the server list refreshes. */
    private fun mergeList(server: List<Conversation>) {
        val current = _conversations.value.associateBy { it.id }
        _conversations.value = server.map { item ->
            val existing = current[item.id]
            item.copy(
                direction = existing?.direction ?: item.direction,
                unread = existing?.unread == true || item.unread,
                messages = existing?.messages ?: item.messages,
                preview = existing?.preview ?: item.preview,
            )
        }
    }

    override suspend fun loadMessages(conversationId: String): List<Message> = withContext(Dispatchers.IO) {
        transcripts.value[conversationId]?.let { return@withContext it }
        // ASSUMPTION: GET /api/messages/{conversationId} returns an array of message objects.
        val request = Request.Builder().url(baseUrl + ApiRoutes.messages(conversationId)).get().build()
        val remote = runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val body = response.body?.string() ?: return@runCatching null
                val array = runCatching {
                    val parsed = apiJson.parseToJsonElement(body)
                    runCatching { parsed.jsonArray }.getOrNull()
                        ?: parsed.jsonObject["messages"]?.jsonArray
                }.getOrNull() ?: return@runCatching null
                array.mapNotNull { element ->
                    runCatching {
                        val obj = element.jsonObject
                        val created = parseTime(obj["createdAt"]?.jsonPrimitive?.content)
                        Message(
                            fromUser = obj["isCreatedByUser"]?.jsonPrimitive?.booleanOrNull == true,
                            text = messageText(obj),
                            time = formatTime(created),
                            createdAt = created,
                            id = obj["messageId"]?.jsonPrimitive?.content ?: "",
                        )
                    }.getOrNull()
                }
            }
        }.getOrNull()

        val messages = remote ?: cache.dao?.messages(conversationId)?.map { cached ->
            Message(fromUser = cached.fromUser, text = cached.text, time = cached.time, createdAt = cached.createdAt, fromVoice = cached.fromVoice, id = cached.id)
        } ?: emptyList()

        if (remote != null) {
            cache.dao?.putMessages(messages.mapIndexed { index, message ->
                CachedMessage(
                    id = message.id.ifBlank { "$conversationId-$index" },
                    conversationId = conversationId,
                    fromUser = message.fromUser,
                    text = message.text,
                    time = message.time,
                    createdAt = message.createdAt,
                    fromVoice = message.fromVoice,
                )
            })
        }
        transcripts.value = transcripts.value + (conversationId to messages)
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(messages = messages) else it
        }
        messages
    }

    override suspend fun deleteConversation(id: String): Boolean = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("arg", buildJsonObject { put("conversationId", id) })
        }.toString()
        val request = Request.Builder().url(baseUrl + ApiRoutes.CONVO_DELETE)
            .delete(payload.toRequestBody(json)).build()
        val ok = runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
        // Remove locally either way so the UI never gets stuck; a refresh restores truth.
        _conversations.value = _conversations.value.filterNot { it.id == id }
        cache.dao?.deleteConversation(id)
        cache.dao?.deleteMessages(id)
        ok
    }

    override suspend fun renameConversation(id: String, title: String): Boolean = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("arg", buildJsonObject {
                put("conversationId", id)
                put("title", title)
            })
        }.toString()
        val request = Request.Builder().url(baseUrl + ApiRoutes.CONVO_UPDATE)
            .post(payload.toRequestBody(json)).build()
        val ok = runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
        if (ok) {
            _conversations.value = _conversations.value.map { if (it.id == id) it.copy(title = title) else it }
        }
        ok
    }

    override suspend fun clearConversations(): Boolean = withContext(Dispatchers.IO) {
        // VERIFIED: DELETE /api/convos/all exists in the fork.
        val request = Request.Builder().url(baseUrl + ApiRoutes.CONVOS + "/all").delete().build()
        val ok = runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
        if (ok) {
            _conversations.value = emptyList()
            cache.dao?.clearConversations()
            cache.dao?.clearMessages()
        }
        ok
    }

    override fun createLocal(title: String, preview: String, language: AppLanguage): Conversation {
        // Local-only placeholder used before the first server sync assigns a real id.
        val chat = Conversation(
            id = "local-" + System.currentTimeMillis(),
            title = title,
            preview = preview,
            time = formatTime(System.currentTimeMillis()),
            group = ChatGroup.TODAY,
            direction = directionForLanguage(language),
        )
        _conversations.value = listOf(chat) + _conversations.value
        return chat
    }

    override fun appendLocalMessage(conversationId: String, message: Message) {
        transcripts.value = transcripts.value + (conversationId to ((transcripts.value[conversationId] ?: emptyList()) + message))
        _conversations.value = _conversations.value.map {
            if (it.id == conversationId) it.copy(messages = it.messages + message, preview = message.text.take(48)) else it
        }
    }

    override fun ensureConversation(id: String?, title: String, language: AppLanguage): Conversation {
        id?.let { existing -> _conversations.value.firstOrNull { it.id == existing } }?.let { return it }
        return createLocal(title, "", language)
    }

    override fun markRead(id: String) {
        _conversations.value = _conversations.value.map { if (it.id == id) it.copy(unread = false) else it }
        scope.launch(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("arg", buildJsonObject { put("conversationId", id) })
            }.toString()
            val request = Request.Builder().url(baseUrl + ApiRoutes.CONVO_SEEN)
                .post(payload.toRequestBody(json)).build()
            runCatching { http.newCall(request).execute().close() }
        }
    }

    override fun streamTurn(conversationId: String?, text: String, voice: Boolean, newChat: Boolean, voiceLanguage: String?): Flow<StreamEvent> = flow {
        // Local-only conversations (offline tool results: clock, convert, qr) do not exist on
        // the server, so continuing them there fails the parent-message lookup with what looks
        // like a network error. Start a fresh server conversation instead, then migrate the
        // local transcript into it so the visible thread stays continuous.
        val localOnly = !newChat && conversationId?.startsWith("local-") == true
        val effectiveId = if (newChat || localOnly) null else conversationId
        var full = StringBuilder()
        var finalConvo: String? = effectiveId
        var failed = false
        generation.stream(effectiveId, text, voice, voiceLanguage).collect { event ->
            when (event) {
                is StreamEvent.TextDelta -> full.append(event.text)
                is StreamEvent.Done -> finalConvo = event.conversationId ?: finalConvo
                is StreamEvent.Error -> failed = true
                else -> Unit
            }
            emit(event)
        }
        // After the stream: fold the reply into the local list so the transcript updates.
        if (!failed && full.isNotEmpty()) {
            val chatId = finalConvo ?: return@flow
            val reply = Message(fromUser = false, text = full.toString().trim(), time = formatTime(System.currentTimeMillis()), createdAt = System.currentTimeMillis())
            val ask = Message(fromUser = true, text = text, time = formatTime(System.currentTimeMillis()), createdAt = System.currentTimeMillis(), fromVoice = voice)
            var prior = transcripts.value[chatId] ?: emptyList()
            if (localOnly && conversationId != null && chatId != conversationId) {
                val orphan = transcripts.value[conversationId] ?: emptyList()
                prior = orphan + prior
                transcripts.value = transcripts.value - conversationId
                // Carry the orphan's list entry over to the server id so the chat list
                // keeps one continuous thread instead of a dead local entry.
                val entry = _conversations.value.firstOrNull { it.id == conversationId }
                _conversations.value = _conversations.value.filterNot { it.id == conversationId }
                if (entry != null && _conversations.value.none { it.id == chatId }) {
                    _conversations.value = listOf(entry.copy(id = chatId)) + _conversations.value
                }
            }
            transcripts.value = transcripts.value + (chatId to (prior + ask + reply))
        }
    }

    /** Agent responses persist visible output in content parts; ordinary/user rows use text. */
    private fun messageText(obj: JsonObject): String {
        primitiveText(obj["text"])?.takeIf { it.isNotBlank() }?.let { return it }
        val content = runCatching { obj["content"]?.jsonArray }.getOrNull() ?: return primitiveText(obj["text"]).orEmpty()
        return content.mapNotNull { part ->
            val partObj = runCatching { part.jsonObject }.getOrNull() ?: return@mapNotNull null
            if ((primitiveText(partObj["type"]) ?: "text") != "text") return@mapNotNull null
            primitiveText(partObj["text"])
                ?: primitiveText(runCatching { partObj["text"]?.jsonObject?.get("value") }.getOrNull())
        }.joinToString("")
    }

    private fun primitiveText(element: JsonElement?): String? =
        runCatching { element?.jsonPrimitive?.content }.getOrNull()

    private fun parseTimeOrNull(iso: String?): Long? {
        if (iso == null) return null
        return runCatching {
            val cleaned = iso.replace("Z", "+0000").replace("+00:00", "+0000")
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).parse(cleaned)?.time
                ?: SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(cleaned)?.time
        }.getOrNull()
    }

    private fun parseTime(iso: String?): Long {
        if (iso == null) return System.currentTimeMillis()
        return runCatching {
            val cleaned = iso.replace("Z", "+0000").replace("+00:00", "+0000")
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US).parse(cleaned)?.time
                ?: SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(cleaned)?.time
                ?: System.currentTimeMillis()
        }.getOrDefault(System.currentTimeMillis())
    }

    private fun formatTime(epoch: Long): String =
        SimpleDateFormat("h:mm a", Locale.US).format(Date(epoch))

    private fun CachedConversation.toModel() = Conversation(
        id = id,
        title = title,
        preview = preview,
        time = time,
        group = chatGroupFor(updatedAt),
        unread = unread,
        direction = runCatching { ChatDirection.valueOf(direction) }.getOrDefault(ChatDirection.LTR),
        updatedAt = updatedAt,
    )
}
