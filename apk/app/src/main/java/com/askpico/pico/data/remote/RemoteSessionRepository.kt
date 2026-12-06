package com.askpico.pico.data.remote

import com.askpico.pico.data.AuthError
import com.askpico.pico.data.AuthResult
import com.askpico.pico.data.Plan
import com.askpico.pico.data.Session
import com.askpico.pico.data.SessionRepository
import com.askpico.pico.data.SessionPersistence
import com.askpico.pico.data.net.ApiRoutes
import com.askpico.pico.data.net.TokenStorage
import com.askpico.pico.data.net.captureRefreshCookie
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Backend session implementation against the LibreChat fork.
 * Logs request ids/status codes only — never credentials, tokens or message text.
 */
class RemoteSessionRepository(
    private val baseUrl: String,
    private val http: OkHttpClient,
    private val store: TokenStorage,
    private val scope: CoroutineScope,
    private val persistence: SessionPersistence? = null,
) : SessionRepository {
    private val json = "application/json; charset=utf-8".toMediaType()
    private val _session = MutableStateFlow(Session())
    override val session: StateFlow<Session> = _session.asStateFlow()

    /** Held between the login response and the 2FA verification step. */
    @Volatile
    private var pendingTempToken: String? = null

    /** On startup: a stored refresh token means the session can be restored silently. */
    override suspend fun restoreSession(): Boolean = withContext(Dispatchers.IO) {
        val refresh = store.loadRefreshToken() ?: return@withContext false
        val request = Request.Builder()
            .url(baseUrl + ApiRoutes.REFRESH)
            .post(ByteArray(0).toRequestBody(null))
            .header("Cookie", "refreshToken=$refresh")
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext false
                response.headers("Set-Cookie").forEach { captureRefreshCookie(it, store) }
                val body = response.body?.string() ?: return@withContext false
                val parsed = apiJson.decodeFromString<LoginResponse>(body)
                val token = parsed.token ?: return@withContext false
                store.accessToken = token
                applyUser(parsed.user)
                true
            }
        }.getOrDefault(false)
    }

    override suspend fun signIn(email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = apiJson.encodeToString(LoginRequest.serializer(), LoginRequest(email.trim(), password))
        val request = Request.Builder().url(baseUrl + ApiRoutes.LOGIN).post(payload.toRequestBody(json)).build()
        try {
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> {
                        response.headers("Set-Cookie").forEach { captureRefreshCookie(it, store) }
                        val parsed = runCatching { apiJson.decodeFromString<LoginResponse>(body) }.getOrNull()
                            ?: return@withContext AuthResult.Failure(AuthError.UNKNOWN)
                        when {
                            parsed.twoFAPending && parsed.tempToken != null -> {
                                pendingTempToken = parsed.tempToken
                                AuthResult.TwoFactorRequired
                            }
                            parsed.token != null -> {
                                store.accessToken = parsed.token
                                applyUser(parsed.user)
                                AuthResult.Success
                            }
                            else -> AuthResult.Failure(AuthError.UNKNOWN)
                        }
                    }
                    // Spec O24: the fork currently answers wrong passwords with 404 on some paths.
                    // Map 400/401/404 on the login route to one safe message. TODO(backend): proper codes.
                    response.code in listOf(400, 401, 404) -> AuthResult.Failure(AuthError.INVALID_CREDENTIALS)
                    response.code in 500..599 -> AuthResult.Failure(AuthError.SERVER)
                    else -> AuthResult.Failure(AuthError.UNKNOWN)
                }
            }
        } catch (e: IOException) {
            AuthResult.Failure(AuthError.NETWORK)
        }
    }

    override suspend fun verifyTwoFactor(code: String): AuthResult = withContext(Dispatchers.IO) {
        val temp = pendingTempToken ?: return@withContext AuthResult.Failure(AuthError.UNKNOWN)
        // ASSUMPTION: 2FA login-verify route + payload. TODO(backend): confirm against deployment.
        val payload = apiJson.encodeToString(TwoFactorLoginRequest.serializer(), TwoFactorLoginRequest(temp, code.trim()))
        val request = Request.Builder().url(baseUrl + ApiRoutes.TWO_FA_LOGIN).post(payload.toRequestBody(json)).build()
        try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext AuthResult.Failure(
                        if (response.code in listOf(400, 401, 404)) AuthError.INVALID_CREDENTIALS else AuthError.SERVER,
                    )
                }
                response.headers("Set-Cookie").forEach { captureRefreshCookie(it, store) }
                val parsed = runCatching { apiJson.decodeFromString<LoginResponse>(response.body?.string().orEmpty()) }.getOrNull()
                if (parsed?.token != null) {
                    store.accessToken = parsed.token
                    pendingTempToken = null
                    applyUser(parsed.user)
                    AuthResult.Success
                } else AuthResult.Failure(AuthError.UNKNOWN)
            }
        } catch (e: IOException) {
            AuthResult.Failure(AuthError.NETWORK)
        }
    }

    override suspend fun signUp(name: String, email: String, password: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = apiJson.encodeToString(
            RegisterRequest.serializer(),
            RegisterRequest(email.trim(), password, password, name.trim()),
        )
        val request = Request.Builder().url(baseUrl + ApiRoutes.REGISTER).post(payload.toRequestBody(json)).build()
        try {
            http.newCall(request).execute().use { response ->
                when {
                    // LibreChat registration does not log in automatically; sign in right after.
                    response.isSuccessful -> signIn(email, password)
                    response.code == 409 -> AuthResult.Failure(AuthError.EMAIL_IN_USE)
                    response.code == 400 -> AuthResult.Failure(AuthError.WEAK_PASSWORD)
                    response.code in 500..599 -> AuthResult.Failure(AuthError.SERVER)
                    else -> AuthResult.Failure(AuthError.UNKNOWN)
                }
            }
        } catch (e: IOException) {
            AuthResult.Failure(AuthError.NETWORK)
        }
    }

    override fun continueAsGuest() {
        // Guest session: install id only, nothing uploaded. Chats stay local (spec section 6).
        _session.value = Session(isGuest = true, name = "Guest", plan = Plan.GUEST)
    }

    override suspend fun signOut() {
        withContext(Dispatchers.IO) {
            runCatching {
                val refresh = store.loadRefreshToken()
                val request = Request.Builder()
                    .url(baseUrl + ApiRoutes.LOGOUT)
                    .post(ByteArray(0).toRequestBody(null))
                    .apply { if (refresh != null) header("Cookie", "refreshToken=$refresh") }
                    .build()
                http.newCall(request).execute().close()
            }
        }
        store.clear()
        persistence?.clear()
        _session.value = Session()
    }

    override fun completeOnboarding(name: String) {
        _session.value = _session.value.copy(name = name.ifBlank { _session.value.name }, onboardingDone = true)
        persistence?.saveOnboardingDone(true)
    }

    override suspend fun updateName(name: String): Boolean {
        val ok = patchUser(buildJsonObject { put("name", name.trim()) }.toString())
        if (ok) _session.value = _session.value.copy(name = name.trim())
        return ok
    }

    override suspend fun updateEmail(email: String): Boolean = false // email change requires currentPassword and uses RemoteAccountRepository

    private suspend fun patchUser(payload: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl + ApiRoutes.UPDATE_PROFILE).patch(payload.toRequestBody(json)).build()
        runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    override fun setPlan(plan: Plan) {
        _session.value = _session.value.copy(plan = plan)
    }

    override fun testLogin(): Boolean = false // remote builds never use the local bypass

    private fun applyUser(user: UserDto?) {
        _session.value = Session(
            isSignedIn = true,
            name = user?.name?.takeIf { it.isNotBlank() } ?: user?.username ?: user?.email?.substringBefore('@') ?: "",
            email = user?.email ?: "",
            plan = Plan.GUEST, // real plan arrives through billing verification
            onboardingDone = _session.value.onboardingDone || persistence?.loadOnboardingDone() == true,
        )
    }
}
