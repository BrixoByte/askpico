package com.askpico.pico

import com.askpico.pico.data.AuthResult
import com.askpico.pico.data.SessionPersistence
import com.askpico.pico.data.local.ChatCachePolicy
import com.askpico.pico.data.net.ApiClient
import com.askpico.pico.data.net.TokenRefresher
import com.askpico.pico.data.net.TokenStorage
import com.askpico.pico.data.remote.RemoteAccountRepository
import com.askpico.pico.data.remote.RemoteChatRepository
import com.askpico.pico.data.remote.RemoteSessionRepository
import com.askpico.pico.data.remote.GenerationClient
import com.askpico.pico.data.StreamEvent
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Executable HTTP-contract tests against the routes read from the Pico backend source. */
class BackendContractTest {
    private lateinit var server: MockWebServer
    private lateinit var baseUrl: String
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    private class FakeTokens : TokenStorage {
        override var accessToken: String? = null
        var refreshToken: String? = null
        override fun saveRefreshToken(token: String) { refreshToken = token }
        override fun loadRefreshToken(): String? = refreshToken
        override fun clear() {
            accessToken = null
            refreshToken = null
        }
    }


    private class FakeSessionPersistence : SessionPersistence {
        var onboardingDone = false
        override fun loadOnboardingDone(): Boolean = onboardingDone
        override fun saveOnboardingDone(done: Boolean) { onboardingDone = done }
        override fun clear() { onboardingDone = false }
    }

    private object NoCache : ChatCachePolicy {
        override val dao = null
    }

    @Before
    fun start() {
        server = MockWebServer()
        server.start()
        baseUrl = server.url("/").toString().removeSuffix("/")
    }

    @After
    fun stop() = server.shutdown()

    @Test
    fun `login parses token user and captures refresh cookie`() = runTest {
        server.enqueue(jsonResponse(200, """{"token":"access-1","user":{"email":"a@b.com","name":"A"}}""")
            .addHeader("Set-Cookie", "refreshToken=refresh-1; Path=/; HttpOnly; Secure"))
        val store = FakeTokens()
        val repo = RemoteSessionRepository(baseUrl, http, store, this)

        val result = repo.signIn(" a@b.com ", "secret")

        assertEquals(AuthResult.Success, result)
        assertEquals("access-1", store.accessToken)
        assertEquals("refresh-1", store.refreshToken)
        assertEquals("a@b.com", repo.session.value.email)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/auth/login", request.path)
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("a@b.com", body["email"]?.jsonPrimitive?.content)
        assertEquals("secret", body["password"]?.jsonPrimitive?.content)
    }

    @Test
    fun `two factor verification uses verify-temp route and verified payload`() = runTest {
        server.enqueue(jsonResponse(200, """{"twoFAPending":true,"tempToken":"temp-1"}"""))
        server.enqueue(jsonResponse(200, """{"token":"access-2","user":{"email":"a@b.com"}}""")
            .addHeader("Set-Cookie", "refreshToken=refresh-2; Path=/; HttpOnly"))
        val store = FakeTokens()
        val repo = RemoteSessionRepository(baseUrl, http, store, this)

        assertEquals(AuthResult.TwoFactorRequired, repo.signIn("a@b.com", "secret"))
        assertEquals(AuthResult.Success, repo.verifyTwoFactor("123456"))

        server.takeRequest() // login
        val verify = server.takeRequest()
        assertEquals("POST", verify.method)
        assertEquals("/api/auth/2fa/verify-temp", verify.path)
        val body = json.parseToJsonElement(verify.body.readUtf8()).jsonObject
        assertEquals("temp-1", body["tempToken"]?.jsonPrimitive?.content)
        assertEquals("123456", body["token"]?.jsonPrimitive?.content)
        assertEquals("access-2", store.accessToken)
        assertEquals("refresh-2", store.refreshToken)
    }

    @Test
    fun `restore session replays refresh cookie and stores rotated cookie`() = runTest {
        server.enqueue(jsonResponse(200, """{"token":"access-3","user":{"email":"a@b.com"}}""")
            .addHeader("Set-Cookie", "refreshToken=refresh-new; Path=/; HttpOnly"))
        val store = FakeTokens().apply { refreshToken = "refresh-old" }
        val repo = RemoteSessionRepository(baseUrl, http, store, this)

        assertTrue(repo.restoreSession())

        val request = server.takeRequest()
        assertEquals("/api/auth/refresh", request.path)
        assertEquals("refreshToken=refresh-old", request.getHeader("Cookie"))
        assertEquals("access-3", store.accessToken)
        assertEquals("refresh-new", store.refreshToken)
    }


    @Test
    fun `remote onboarding completion survives session restore`() = runTest {
        server.enqueue(jsonResponse(200, """{"token":"access-4","user":{"email":"a@b.com","name":"A"}}"""))
        val store = FakeTokens().apply { refreshToken = "refresh-old" }
        val persistence = FakeSessionPersistence()
        val repo = RemoteSessionRepository(baseUrl, http, store, this, persistence)

        repo.completeOnboarding("A")
        assertTrue(persistence.onboardingDone)
        assertTrue(repo.restoreSession())
        assertTrue(repo.session.value.onboardingDone)
    }

    @Test
    fun `conversation list uses limit and derives unread from server markers`() = runTest {
        server.enqueue(jsonResponse(200, """
            {"conversations":[{"conversationId":"conv-1","title":"Server chat","updatedAt":"2026-01-03T10:00:00.000Z","lastResponseAt":"2026-01-03T10:00:00.000Z","lastSeenAt":"2026-01-02T10:00:00.000Z","isMarkedUnread":false}]}
        """.trimIndent()))
        val repo = chatRepository()

        repo.refresh()

        val request = server.takeRequest()
        assertEquals("/api/convos?limit=50", request.path)
        val conversation = repo.conversations.value.single()
        assertEquals("conv-1", conversation.id)
        assertTrue(conversation.unread)
        assertFalse(repo.offline.value)
    }

    @Test
    fun `messages endpoint parses boolean user flags as booleans`() = runTest {
        server.enqueue(jsonResponse(200, """
            [{"messageId":"m1","text":"hello","isCreatedByUser":true,"createdAt":"2026-01-03T10:00:00.000Z"},{"messageId":"m2","text":"","content":[{"type":"text","text":"hi"}],"isCreatedByUser":false,"createdAt":"2026-01-03T10:01:00.000Z"}]
        """.trimIndent()))
        val repo = chatRepository()

        val messages = repo.loadMessages("conv-1")

        val request = server.takeRequest()
        assertEquals("/api/messages/conv-1", request.path)
        assertEquals(listOf(true, false), messages.map { it.fromUser })
        assertEquals(listOf("m1", "m2"), messages.map { it.id })
        assertEquals(listOf("hello", "hi"), messages.map { it.text })
    }

    @Test
    fun `rename delete clear and seen use verified conversation routes and bodies`() = runTest {
        repeat(4) { server.enqueue(jsonResponse(200, "{}")) }
        val repo = chatRepository()

        assertTrue(repo.renameConversation("conv-1", "New title"))
        assertTrue(repo.deleteConversation("conv-1"))
        assertTrue(repo.clearConversations())
        repo.markRead("conv-1")

        val rename = server.takeRequest()
        assertEquals("POST", rename.method)
        assertEquals("/api/convos/update", rename.path)
        val renameBody = json.parseToJsonElement(rename.body.readUtf8()).jsonObject
        val renameArg = renameBody["arg"]!!.jsonObject
        assertEquals("conv-1", renameArg["conversationId"]?.jsonPrimitive?.content)
        assertEquals("New title", renameArg["title"]?.jsonPrimitive?.content)

        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/api/convos/", delete.path)
        val deleteBody = json.parseToJsonElement(delete.body.readUtf8()).jsonObject
        assertEquals("conv-1", deleteBody["arg"]!!.jsonObject["conversationId"]?.jsonPrimitive?.content)

        val clear = server.takeRequest()
        assertEquals("DELETE", clear.method)
        assertEquals("/api/convos/all", clear.path)

        val seen = server.takeRequest()
        assertEquals("POST", seen.method)
        assertEquals("/api/convos/seen", seen.path)
        val seenBody = json.parseToJsonElement(seen.body.readUtf8()).jsonObject
assertEquals("conv-1", seenBody["arg"]!!.jsonObject["conversationId"]?.jsonPrimitive?.content)
    }

    @Test
    fun `email change uses verified two step request endpoint and payload`() = runTest {
        server.enqueue(jsonResponse(200, """{"message":"sent"}"""))
        val repo = RemoteAccountRepository(baseUrl, http)

        assertTrue(repo.changeEmail("new@example.com", "current-password"))

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/user/email/change", request.path)
        val body = json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("new@example.com", body["newEmail"]?.jsonPrimitive?.content)
        assertEquals("current-password", body["currentPassword"]?.jsonPrimitive?.content)
    }

    @Test
    fun `account deletion uses verified delete route`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        val repo = RemoteAccountRepository(baseUrl, http)

        assertTrue(repo.deleteAccount())

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/api/user/delete", request.path)
    }


    @Test
    fun `every api request identifies the native android client`() {
        server.enqueue(jsonResponse(200, "{}"))
        val tokens = FakeTokens().apply { accessToken = "token-1" }
        val client = ApiClient.create(baseUrl, tokens, object : TokenRefresher {
            override fun refresh(): String? = null
        })

        client.newCall(okhttp3.Request.Builder().url(baseUrl + "/api/config").build()).execute().close()

        val request = server.takeRequest()
        assertEquals("android", request.getHeader("X-Pico-Client"))
        assertEquals("Bearer token-1", request.getHeader("Authorization"))
    }

    @Test
    fun `generation prefers the openrouter claude haiku model over the agents endpoint`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        server.enqueue(jsonResponse(200, """{"agents":{"type":"agents","order":1},"OpenRouter":{"type":"custom","order":2}}"""))
        server.enqueue(jsonResponse(200, """{"OpenRouter":["model-1","anthropic/claude-haiku-5.5"]}"""))
        server.enqueue(jsonResponse(200, """{"streamId":"conv-1","conversationId":"conv-1","generationCreatedAt":1234,"responseMessageId":"resp-pre","status":"started","generationProtocolVersion":2}"""))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "text/event-stream").setBody("""
            event: message
            data: {"final":true,"terminalStatus":"complete","conversation":{"conversationId":"conv-1"},"responseMessage":{"messageId":"resp-1","conversationId":"conv-1","text":"Hi"},"generationProtocolVersion":2}

        """.trimIndent()))
        val client = GenerationClient(baseUrl, http)

        client.stream(null, "hi", voice = true).toList()

        server.takeRequest()
        server.takeRequest()
        server.takeRequest()
        val payload = json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals("OpenRouter", payload["endpoint"]?.jsonPrimitive?.content)
        assertEquals("anthropic/claude-haiku-5.5", payload["model"]?.jsonPrimitive?.content)
    }

    @Test
    fun `non json start reply is a server error not a network error`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        server.enqueue(jsonResponse(200, """{"OpenRouter":{"type":"custom","userProvide":false}}"""))
        server.enqueue(jsonResponse(200, """{"OpenRouter":["model-1"]}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("event: error\ndata: {\"message\":\"Illegal request\"}\n"))
        val client = GenerationClient(baseUrl, http)

        val events = client.stream(null, "hi", voice = true).toList()

        assertEquals(listOf<StreamEvent>(StreamEvent.Error(com.askpico.pico.data.StreamError.UNKNOWN)), events)
    }

    @Test
    fun `generation starts endpoint turn then reads protocol v2 stream`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        server.enqueue(jsonResponse(200, """{"OpenRouter":{"type":"custom","userProvide":false}}"""))
        server.enqueue(jsonResponse(200, """{"OpenRouter":["model-1","model-2"]}"""))
        server.enqueue(jsonResponse(200, """{"streamId":"conv-1","conversationId":"conv-1","generationCreatedAt":1234,"responseMessageId":"resp-pre","status":"started","generationProtocolVersion":2}"""))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "text/event-stream").setBody("""
            event: message
            data: {"created":true,"message":{"conversationId":"conv-1"}}

            event: message
            data: {"event":"on_message_delta","data":{"delta":{"content":[{"type":"text","text":"Hello "}]}}}

            event: message
            data: {"event":"on_message_delta","data":{"delta":{"content":[{"type":"text","text":"world"}]}}}

            event: message
            data: {"final":true,"terminalStatus":"complete","conversation":{"conversationId":"conv-1"},"responseMessage":{"messageId":"resp-1","conversationId":"conv-1","text":"","content":[{"type":"text","text":"Hello world"}]},"generationProtocolVersion":2}

        """.trimIndent()))
        val client = GenerationClient(baseUrl, http)

        val events = client.stream(null, "hi", voice = true).toList()

        assertEquals(listOf("Hello ", "world"), events.filterIsInstance<StreamEvent.TextDelta>().map { it.text })
        val done = events.filterIsInstance<StreamEvent.Done>().single()
        assertEquals("Hello world", done.fullText)
        assertEquals("conv-1", done.conversationId)
        assertEquals("resp-1", done.messageId)

        assertEquals("/api/config", server.takeRequest().path)
        assertEquals("/api/endpoints", server.takeRequest().path)
        assertEquals("/api/models?endpoint=OpenRouter", server.takeRequest().path)
        val start = server.takeRequest()
        assertEquals("POST", start.method)
        assertEquals("/api/agents/chat/OpenRouter", start.path)
        assertEquals("2", start.getHeader("X-Pico-Generation-Protocol"))
        assertEquals("2", start.getHeader("X-LibreChat-Generation-Protocol"))
        val payload = json.parseToJsonElement(start.body.readUtf8()).jsonObject
        assertEquals("OpenRouter", payload["endpoint"]?.jsonPrimitive?.content)
        assertEquals("custom", payload["endpointType"]?.jsonPrimitive?.content)
        assertEquals("model-1", payload["model"]?.jsonPrimitive?.content)
        assertEquals("new", payload["conversationId"]?.jsonPrimitive?.content)
        assertEquals("00000000-0000-0000-0000-000000000000", payload["parentMessageId"]?.jsonPrimitive?.content)
        assertEquals("voice", payload["requestType"]?.jsonPrimitive?.content)
        assertTrue(payload["promptPrefix"]?.jsonPrimitive?.content.orEmpty().contains("voice assistant"))
        assertEquals(2, payload["generationProtocolVersion"]?.jsonPrimitive?.content?.toInt())
        val messageId = payload["messageId"]?.jsonPrimitive?.content.orEmpty()
        assertTrue(messageId.isNotBlank())
        assertEquals(messageId + "__0", payload["overrideUserMessageId"]?.jsonPrimitive?.content)
        assertTrue(payload["clientRequestId"]?.jsonPrimitive?.content.orEmpty().isNotBlank())
        assertTrue(payload["timezone"]?.jsonPrimitive?.content.orEmpty().isNotBlank())

        val stream = server.takeRequest()
        assertEquals("GET", stream.method)
        assertEquals("/api/agents/chat/stream/conv-1?generationCreatedAt=1234&generationProtocolVersion=2", stream.path)
        assertEquals("2", stream.getHeader("X-Pico-Generation-Protocol"))
    }

    @Test
    fun `generation continuation uses newest stored message as parent`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        server.enqueue(jsonResponse(200, """{"OpenRouter":{"type":"custom"}}"""))
        server.enqueue(jsonResponse(200, """{"OpenRouter":["model-1"]}"""))
        server.enqueue(jsonResponse(200, """
            [{"messageId":"m1","isCreatedByUser":true},{"messageId":"m2","isCreatedByUser":false}]
        """.trimIndent()))
        server.enqueue(jsonResponse(200, """{"streamId":"conv-1","conversationId":"conv-1","generationCreatedAt":1234,"responseMessageId":"resp-pre","status":"started","generationProtocolVersion":2}"""))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "text/event-stream").setBody("""
            event: message
            data: {"final":true,"terminalStatus":"complete","conversation":{"conversationId":"conv-1"},"responseMessage":{"messageId":"resp-1","conversationId":"conv-1","content":[{"type":"text","text":{"value":"Answer"}}]},"generationProtocolVersion":2}
        """.trimIndent()))
        val client = GenerationClient(baseUrl, http)

        val events = client.stream("conv-1", "follow up", voice = false).toList()

        assertEquals("Answer", events.filterIsInstance<StreamEvent.TextDelta>().single().text)
        assertEquals("Answer", events.filterIsInstance<StreamEvent.Done>().single().fullText)
        server.takeRequest() // config
        server.takeRequest() // endpoints
        server.takeRequest() // models
        assertEquals("/api/messages/conv-1", server.takeRequest().path)
        val start = server.takeRequest()
        val payload = json.parseToJsonElement(start.body.readUtf8()).jsonObject
        assertEquals("conv-1", payload["conversationId"]?.jsonPrimitive?.content)
        assertEquals("m2", payload["parentMessageId"]?.jsonPrimitive?.content)
        assertFalse(payload.containsKey("requestType"))
        assertFalse(payload.containsKey("promptPrefix"))
    }


    @Test
    fun `resumed generation replays sync snapshot before pending suffix`() = runTest {
        server.enqueue(jsonResponse(200, "{}"))
        server.enqueue(jsonResponse(200, """{"OpenRouter":{"type":"custom"}}"""))
        server.enqueue(jsonResponse(200, """{"OpenRouter":["model-1"]}"""))
        server.enqueue(jsonResponse(200, """{"streamId":"conv-1","conversationId":"conv-1","generationCreatedAt":1234,"responseMessageId":"resp-pre","status":"resumed","generationProtocolVersion":2}"""))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "text/event-stream").setBody("""
            event: message
            data: {"sync":true,"resumeState":{"conversationId":"conv-1","responseMessageId":"resp-pre","aggregatedContent":[{"type":"text","text":"Hello"}]},"pendingEvents":[{"event":"on_message_delta","data":{"delta":{"content":{"type":"text","text":" world"}}}}]}

            event: message
            data: {"final":true,"conversation":{"conversationId":"conv-1"},"responseMessage":{"messageId":"resp-1","conversationId":"conv-1","content":[{"type":"text","text":"Hello world"}]},"generationProtocolVersion":2}

        """.trimIndent()))
        val client = GenerationClient(baseUrl, http)

        val events = client.stream(null, "hi", voice = false).toList()

        assertEquals(listOf("Hello", " world"), events.filterIsInstance<StreamEvent.TextDelta>().map { it.text })
        assertEquals("Hello world", events.filterIsInstance<StreamEvent.Done>().single().fullText)
        server.takeRequest() // config
        server.takeRequest() // endpoints
        server.takeRequest() // models
        server.takeRequest() // start
        assertEquals(
            "/api/agents/chat/stream/conv-1?resume=true&generationCreatedAt=1234&generationProtocolVersion=2",
            server.takeRequest().path,
        )
    }

    private fun chatRepository(): RemoteChatRepository =
        RemoteChatRepository(
            baseUrl = baseUrl,
            http = http,
            context = null,
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            cachePolicy = NoCache,
            autoRefresh = false,
        )

    private fun jsonResponse(code: Int, body: String): MockResponse =
        MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
}
