package com.askpico.pico.data.remote

import com.askpico.pico.data.StreamError
import com.askpico.pico.data.StreamEvent
import com.askpico.pico.data.net.ApiRoutes
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Generation over the backend's resumable protocol v2: the turn is POSTed first,
 * then its events are read from the returned conversation-scoped stream id.
 * Voice turns are ordinary turns with requestType = "voice" (spec O5, TODO(backend): confirm).
 */
class GenerationClient(
    private val baseUrl: String,
    private val http: OkHttpClient,
    private val debugLog: (String) -> Unit = {},
) {
    private val json = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var cachedEndpointOptions: JsonObject? = null

    fun stream(conversationId: String?, text: String, voice: Boolean, voiceLanguage: String? = null): Flow<StreamEvent> = flow {
        val endpointOptions = loadEndpointOptions() ?: run {
            debugLog("endpoint-options unavailable")
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }
        val endpoint = endpointOptions.string("endpoint") ?: run {
            debugLog("endpoint missing in options")
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }
        debugLog("endpoint resolved endpoint=$endpoint newConversation=${conversationId == null}")
        val parentMessageId = if (conversationId == null) {
            NO_PARENT
        } else {
            findParentMessageId(conversationId) ?: run {
                debugLog("parent-message lookup failed conversation=true")
                emit(StreamEvent.Error(StreamError.NETWORK))
                return@flow
            }
        }

        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"))
        val userMessageId = UUID.randomUUID().toString()
        val payload = buildJsonObject {
            endpointOptions.forEach { (key, value) ->
                if (value !is JsonNull) put(key, value)
            }
            put("endpoint", endpoint)
            put("text", text)
            put("sender", "User")
            put("clientTimestamp", now)
            put("timezone", TimeZone.getDefault().id)
            put("isCreatedByUser", true)
            put("error", false)
            put("messageId", userMessageId)
            put("overrideUserMessageId", userMessageId + COMMON_DIVIDER + "0")
            put("parentMessageId", parentMessageId)
            put("conversationId", conversationId ?: NEW_CONVO)
            put("isContinued", false)
            put("isTemporary", false)
            put("clientRequestId", UUID.randomUUID().toString())
            put("generationProtocolVersion", GENERATION_PROTOCOL_VERSION)
            if (voice) {
                put("requestType", "voice") // spec O5 constant; TODO(backend) confirm
                put("promptPrefix", voicePromptPrefix(voiceLanguage))
            }
        }.toString()

        val startRequest = Request.Builder()
            .url(baseUrl + ApiRoutes.GENERATION + "/" + pathEncode(endpoint))
            .post(payload.toRequestBody(json))
            .header("Accept", "application/json")
            .header(PROTOCOL_HEADER, GENERATION_PROTOCOL_VERSION.toString())
            .header(LEGACY_PROTOCOL_HEADER, GENERATION_PROTOCOL_VERSION.toString())
            .build()
        val startBody = try {
            http.newCall(startRequest).execute().use { response ->
                debugLog("start http=${response.code}")
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    debugLog("start rejected detail=${body.take(160).replace('\n', ' ')}")
                    emit(StreamEvent.Error(if (response.code in 500..599) StreamError.SERVER else StreamError.UNKNOWN))
                    return@flow
                }
                body
            }
        } catch (e: Exception) {
            debugLog("start connect failed type=${e.javaClass.simpleName}")
            emit(StreamEvent.Error(StreamError.NETWORK))
            return@flow
        }
        val start = runCatching { apiJson.parseToJsonElement(startBody).jsonObject }.getOrElse {
            // The request reached the server; a non-JSON reply is a server-side rejection, not a lost connection.
            debugLog("start body not json bytes=${startBody.length} shape=${startBody.take(60).replace('\n', ' ')}")
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }

        if (start["generationProtocolVersion"]?.jsonPrimitive?.longOrNull != GENERATION_PROTOCOL_VERSION.toLong()) {
            debugLog("start protocol mismatch")
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }
        val status = start.string("status")
        if (status == "settled" || status == "replaced") {
            // These are duplicate/replacement control states. Mobile starts one turn at a time,
            // so they are outside the ordinary path rather than something to guess around.
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }
        val streamId = start.string("streamId")
        val generationCreatedAt = start["generationCreatedAt"]?.jsonPrimitive?.longOrNull
        var conversation = start.string("conversationId")
        var message = start.string("responseMessageId")
        if (streamId.isNullOrBlank() || generationCreatedAt == null) {
            debugLog("start missing stream metadata status=$status")
            emit(StreamEvent.Error(StreamError.UNKNOWN))
            return@flow
        }
        debugLog("start accepted status=$status")

        val streamUrl = buildString {
            append(baseUrl + ApiRoutes.GENERATION + "/stream/" + pathEncode(streamId))
            append('?')
            if (status == "resumed") append("resume=true&")
            append("generationCreatedAt=").append(generationCreatedAt)
            append("&generationProtocolVersion=").append(GENERATION_PROTOCOL_VERSION)
        }
        val streamRequest = Request.Builder()
            .url(streamUrl)
            .get()
            .header("Accept", "text/event-stream")
            .header(PROTOCOL_HEADER, GENERATION_PROTOCOL_VERSION.toString())
            .header(LEGACY_PROTOCOL_HEADER, GENERATION_PROTOCOL_VERSION.toString())
            .build()
        val response = try {
            streamingHttp().newCall(streamRequest).execute()
        } catch (e: Exception) {
            debugLog("stream connect failed type=${e.javaClass.simpleName}")
            emit(StreamEvent.Error(StreamError.NETWORK))
            return@flow
        }

        response.use { res ->
            debugLog("stream http=${res.code}")
            if (!res.isSuccessful) {
                emit(StreamEvent.Error(if (res.code in 500..599) StreamError.SERVER else StreamError.UNKNOWN))
                return@use
            }
            val source = res.body?.source() ?: run {
                emit(StreamEvent.Error(StreamError.UNKNOWN))
                return@use
            }

            val streamed = StringBuilder()
            var finalText: String? = null
            var terminalSeen = false
            var terminalFailed = false
            var eventName = "message"
            var eventData = StringBuilder()
            val pendingDeltas = ArrayDeque<String>()

            var lastFrame = ""
            fun dispatchFrame(frameData: String): Boolean {
                lastFrame = frameData
                val frame = parseFrame(frameData, eventName) ?: return false
                frame.conversationId?.let { conversation = it }
                frame.messageId?.let { message = it }
                if (frame.failed) {
                    terminalFailed = true
                    terminalSeen = true
                    return true
                }
                frame.finalText?.let { finalText = it }
                // A resume sync carries the existing snapshot plus uncovered pending deltas;
                // replay history first, then append the pending suffix.
                frame.legacyText?.let { cumulative ->
                    if (cumulative.startsWith(streamed.toString())) {
                        val diff = cumulative.substring(streamed.length)
                        if (diff.isNotEmpty()) {
                            streamed.append(diff)
                            pendingDeltas.add(diff)
                        }
                    }
                }
                frame.delta?.takeIf { delta -> delta.isNotEmpty() }?.let { delta ->
                    streamed.append(delta)
                    pendingDeltas.add(delta)
                }
                if (frame.terminal) terminalSeen = true
                return frame.terminal
            }

            var sawTransportError = false
            while (true) {
                val line = try {
                    source.readUtf8Line()
                } catch (e: Exception) {
                    sawTransportError = true
                    null
                } ?: break
                when {
                    line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()
                    line.startsWith("data:") -> eventData.append(line.removePrefix("data:").trim()).append('\n')
                    line.startsWith(":") -> Unit // SSE heartbeat/keepalive comment
                    line.isEmpty() && eventData.isNotEmpty() -> {
                        val terminal = dispatchFrame(eventData.toString())
                        while (pendingDeltas.isNotEmpty()) emit(StreamEvent.TextDelta(pendingDeltas.removeFirst()))
                        eventData = StringBuilder()
                        eventName = "message"
                        if (terminal) break
                    }
                }
            }
            if (!terminalSeen && !sawTransportError && eventData.isNotEmpty()) {
                terminalSeen = dispatchFrame(eventData.toString())
                while (pendingDeltas.isNotEmpty()) emit(StreamEvent.TextDelta(pendingDeltas.removeFirst()))
            }

            if (terminalFailed) {
                debugLog("stream terminal failed")
                emit(StreamEvent.Error(StreamError.SERVER))
            } else if (terminalSeen) {
                val authoritative = finalText?.takeIf { it.isNotBlank() } ?: streamed.toString()
                if (authoritative.startsWith(streamed.toString()) && authoritative.length > streamed.length) {
                    emit(StreamEvent.TextDelta(authoritative.substring(streamed.length)))
                }
                if (authoritative.isNotBlank()) {
                    debugLog("stream done length=${authoritative.length}")
                    emit(StreamEvent.Done(authoritative, conversation, message))
                } else {
                    debugLog("stream terminal empty ${frameShape(lastFrame)}")
                    emit(StreamEvent.Error(StreamError.UNKNOWN))
                }
            } else {
                debugLog("stream ended without terminal transportError=$sawTransportError")
                emit(StreamEvent.Error(StreamError.NETWORK))
            }
        }
    }.flowOn(Dispatchers.IO)

    /** Debug summary of a frame's structure only: keys and content part types, never text. */
    private fun frameShape(data: String): String = runCatching {
        val root = apiJson.parseToJsonElement(data).jsonObject
        val message = root["responseMessage"].asObject()
        val parts = message?.get("content").asArray()?.map { it.asObject()?.string("type") ?: "?" }
        "keys=${root.keys.sorted()} messageKeys=${message?.keys?.sorted()} parts=$parts"
    }.getOrElse { "unparsable" }

    private fun streamingHttp(): OkHttpClient =
        http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).build()

    /**
     * Resolves the same default the web client would use: a default model spec when configured,
     * otherwise the first available endpoint plus the first model in that endpoint's catalog.
     */
    private fun loadEndpointOptions(): JsonObject? {
        cachedEndpointOptions?.let { return it }
        val resolved = loadModelSpecOptions() ?: loadDefaultEndpointOptions()
        if (resolved != null) cachedEndpointOptions = resolved
        return resolved
    }

    private fun loadModelSpecOptions(): JsonObject? {
        val request = Request.Builder().url(baseUrl + "/api/config").get().build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = apiJson.parseToJsonElement(response.body?.string().orEmpty()).asObject() ?: return@use null
                val specs = root["modelSpecs"].asObject()?.get("list").asArray().orEmpty()
                if (specs.isEmpty()) return@use null
                val spec = specs.firstOrNull {
                    it.asObject()?.get("default")?.jsonPrimitive?.booleanOrNull == true
                } ?: specs.firstOrNull {
                    it.asObject()?.get("softDefault")?.jsonPrimitive?.booleanOrNull == true
                } ?: specs.first()
                val specObject = spec.asObject() ?: return@use null
                val preset = specObject["preset"].asObject() ?: return@use null
                val endpoint = preset.string("endpoint")
                    ?: if (preset.string("agent_id") != null) "agents" else null
                if (endpoint == null) return@use null
                buildJsonObject {
                    preset.forEach { (key, value) -> if (value !is JsonNull) put(key, value) }
                    put("endpoint", endpoint)
                    specObject.string("name")?.let { put("spec", it) }
                }
            }
        }.getOrNull()
    }

    private fun loadDefaultEndpointOptions(): JsonObject? {
        val endpointsRequest = Request.Builder().url(baseUrl + "/api/endpoints").get().build()
        val selected = runCatching {
            http.newCall(endpointsRequest).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = apiJson.parseToJsonElement(response.body?.string().orEmpty()).asObject() ?: return@use null
                root.entries.mapNotNull { entry ->
                    val config = entry.value.asObject() ?: return@mapNotNull null
                    if (entry.key == "assistants" || entry.key == "azureAssistants") return@mapNotNull null
                    entry.key to config
                }.sortedBy { (key, config) -> if (key == PREFERRED_ENDPOINT) -1L else config["order"].longValue() ?: 9999L }.firstOrNull()
            }
        }.getOrNull() ?: return null

        val (endpoint, endpointConfig) = selected
        val endpointType = endpointConfig.string("type")
        val model = loadDefaultModel(endpoint)
        return buildJsonObject {
            put("endpoint", endpoint)
            endpointType?.let { put("endpointType", it) }
            model?.let { put("model", it) }
        }
    }

    private fun loadDefaultModel(endpoint: String): String? {
        val encoded = URLEncoder.encode(endpoint, Charsets.UTF_8.name())
        val request = Request.Builder().url(baseUrl + "/api/models?endpoint=" + encoded).get().build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = apiJson.parseToJsonElement(response.body?.string().orEmpty())
                val models = root.asObject()?.get(endpoint).asArray()
                    ?: root.asArray()
                    ?: return@use null
                (models.firstOrNull { it.stringValue() == PREFERRED_MODEL } ?: models.firstOrNull()).stringValue()
            }
        }.getOrNull()
    }

    /** New conversations use the root sentinel; continuations append under the newest row. */
    private fun findParentMessageId(conversationId: String): String? {
        val request = Request.Builder().url(baseUrl + ApiRoutes.messages(conversationId)).get().build()
        return runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = apiJson.parseToJsonElement(response.body?.string().orEmpty())
                val messages = root.asArray()
                    ?: root.asObject()?.get("messages").asArray()
                    ?: return@use null
                if (messages.isEmpty()) return@use NO_PARENT
                messages.lastOrNull()?.asObject()?.string("messageId") ?: NO_PARENT
            }
        }.getOrNull()
    }

    private data class Frame(
        val delta: String? = null,
        val legacyText: String? = null,
        val finalText: String? = null,
        val conversationId: String? = null,
        val messageId: String? = null,
        val terminal: Boolean = false,
        val failed: Boolean = false,
    )

    private fun parseFrame(data: String, eventName: String): Frame? {
        val parsed = runCatching { apiJson.parseToJsonElement(data.trim()).jsonObject }.getOrNull() ?: return null
        if (eventName == "error") {
            return Frame(terminal = true, failed = true)
        }
        // Frame discrimination follows the backend/web contract: final, created,
        // event, sync, type, message, ready. `final` wins even if other keys exist.
        if (parsed["final"].booleanValue() == true) {
            val responseMessage = parsed["responseMessage"].asObject()
            val conversationObject = parsed["conversation"].asObject()
            val failed = parsed.string("terminalStatus") == "error" || parsed["error"] != null
            return Frame(
                finalText = responseMessage?.let(::messageText),
                conversationId = conversationObject?.string("conversationId")
                    ?: responseMessage?.string("conversationId"),
                messageId = responseMessage?.string("messageId"),
                terminal = true,
                failed = failed,
            )
        }
        if (parsed["created"].booleanValue() == true) {
            return Frame(conversationId = parsed["message"].asObject()?.string("conversationId"))
        }
        if (parsed["event"].stringValue() == "on_message_delta") {
            return Frame(delta = deltaText(parsed["data"]))
        }
        if (parsed["sync"].booleanValue() == true) {
            val state = parsed["resumeState"].asObject()
            val pendingDelta = parsed["pendingEvents"].asArray().orEmpty()
                .filter { it.asObject()?.get("event").stringValue() == "on_message_delta" }
                .joinToString("") { deltaText(it.asObject()?.get("data")).orEmpty() }
            return Frame(
                legacyText = contentText(state?.get("aggregatedContent")),
                delta = pendingDelta,
                conversationId = state?.string("conversationId") ?: parsed.string("conversationId"),
                messageId = state?.string("responseMessageId"),
            )
        }
        if (parsed["message"].booleanValue() == true) {
            return Frame(legacyText = parsed.string("text"))
        }
        return null
    }

    /** Message deltas are arrays in the typed contract, with older single-object
     * shapes still accepted because backend tests and rolling versions emit both. */
    private fun deltaText(data: JsonElement?): String? {
        val content = data.asObject()?.get("delta").asObject()?.get("content")
        return contentText(content)
    }

    private fun contentText(content: JsonElement?): String? {
        val array = content.asArray()
        if (array != null) {
            return array.mapNotNull { part ->
                val obj = part.asObject()
                if ((obj?.string("type") ?: "text") == "text") obj?.textValue("text") else null
            }.joinToString("").takeIf { it.isNotEmpty() }
        }
        val obj = content.asObject() ?: return null
        if ((obj.string("type") ?: "text") != "text") return null
        return obj.textValue("text")
    }

    /** Extracts visible text parts from a stored/streamed agent response message. */
    private fun messageText(message: JsonObject): String? {
        message.string("text")?.takeIf { it.isNotBlank() }?.let { return it }
        return contentText(message["content"])?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.string(key: String): String? = get(key).stringValue()

    private fun JsonElement?.stringValue(): String? =
        runCatching { (this as? JsonPrimitive)?.contentOrNull }.getOrNull()

    private fun JsonElement?.booleanValue(): Boolean? =
        runCatching { (this as? JsonPrimitive)?.booleanOrNull }.getOrNull()

    private fun JsonElement?.longValue(): Long? =
        runCatching { (this as? JsonPrimitive)?.longOrNull }.getOrNull()

    private fun JsonElement?.asObject(): JsonObject? =
        runCatching { this?.jsonObject }.getOrNull()

    private fun JsonElement?.asArray() =
        runCatching { this?.jsonArray }.getOrNull()

    private fun JsonObject.textValue(key: String): String? {
        val value = get(key) ?: return null
        value.stringValue()?.let { return it }
        return value.asObject()?.string("value")
    }

    private fun pathEncode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    /** Spoken-style contract for voice turns, built per turn so the model knows the phone's
     *  real local date and time. The reply is read aloud: short, plain speech in the user's
     *  own language, never markup or equations. Bare results only for pure calculations. */
    private fun voicePromptPrefix(voiceLanguage: String?): String {
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy, h:mm a"))
        val zone = TimeZone.getDefault().id
        // Strict language enforcement (owner request): the reply language follows the voice
        // setting, never the input language. Without this the model mirrors whatever language
        // it detects, and an English question in Urdu mode gets an English answer.
        val replyLanguage = if (voiceLanguage?.startsWith("ur") == true) "Urdu" else "English"
        return "You are Pico, a voice assistant. Your answers are spoken aloud. " +
            "The current local date and time on the user's phone is $now, timezone $zone. " +
            "Always answer in the shortest spoken form that fully answers the question: plain sentences, " +
            "no markdown, no lists, no equations, no formatting symbols. " +
            "Only when the question is nothing but a short calculation, like what is two plus two, " +
            "answer with just the result in words. When a calculation is part of a bigger question, " +
            "answer the whole question properly and include the result. " +
            "Always reply in $replyLanguage only, even when the user speaks or writes another language. " +
            "Never switch languages. " +
            "Keep the whole answer within 60 to 80 words, one idea per sentence. " +
            "Natural connectors: " + (if (replyLanguage == "Urdu") "achha, dekhiye, is ka matlab, simple words mein." else "okay, you see, that means, in simple words.") + " " +
            "Optional voice style tags, used sparingly and never in lists: [whisper]...[/whisper] for a private aside, " +
            "[excited]...[/excited] for good news, [sad]...[/sad] for sympathy, [soft]...[/soft] for gentle reassurance, " +
            "[serious]...[/serious] for a warning, [breath] before a longer answer, [pause:600] for a beat. " +
            "Use a tag only when the feeling is clear. Never write any other bracketed text."
    }

    private companion object {
        const val GENERATION_PROTOCOL_VERSION = 2
        const val PROTOCOL_HEADER = "X-Pico-Generation-Protocol"
        const val LEGACY_PROTOCOL_HEADER = "X-LibreChat-Generation-Protocol"
        const val NO_PARENT = "00000000-0000-0000-0000-000000000000"
        const val NEW_CONVO = "new"
        const val COMMON_DIVIDER = "__"
        const val PREFERRED_ENDPOINT = "OpenRouter"
        const val PREFERRED_MODEL = "anthropic/claude-haiku-5.5"
    }
}
