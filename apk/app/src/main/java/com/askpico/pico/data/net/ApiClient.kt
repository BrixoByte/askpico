package com.askpico.pico.data.net

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/** Refresh strategy behind an interface so the cookie/body variants can be swapped (spec O6). */
interface TokenRefresher {
    /** Returns a fresh access token, or null when the session is unrecoverable. */
    fun refresh(): String?
}

/**
 * Cookie-based refresh: the deployment issues the refresh token as an httpOnly cookie on login.
 * Native replays the stored cookie value to /api/auth/refresh.
 * ASSUMPTION to verify: the cookie is accepted without browser-only constraints (spec O6).
 */
class CookieTokenRefresher(
    private val baseUrl: String,
    private val store: TokenStorage,
) : TokenRefresher {
    override fun refresh(): String? {
        val refresh = store.loadRefreshToken() ?: return null
        val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).build()
        val request = Request.Builder()
            .url(baseUrl + ApiRoutes.REFRESH)
            .post(okhttp3.RequestBody.create(null, ByteArray(0)))
            .header("Cookie", "refreshToken=$refresh")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                // Capture a rotated refresh cookie when the server sends one.
                response.headers("Set-Cookie").forEach { captureRefreshCookie(it, store) }
                val json = Json.parseToJsonElement(body).jsonObject
                json["token"]?.jsonPrimitive?.content
            }
        }.getOrNull()
    }
}

/** Extracts the refreshToken cookie value out of a Set-Cookie header. */
fun captureRefreshCookie(setCookie: String, store: TokenStorage) {
    val first = setCookie.split(';').firstOrNull() ?: return
    val parts = first.split('=', limit = 2)
    if (parts.size == 2 && parts[0].trim() == "refreshToken" && parts[1].isNotBlank()) {
        store.saveRefreshToken(parts[1].trim())
    }
}

/**
 * OkHttp client with:
 * - auth interceptor adding the in-memory access token,
 * - a single-flight authenticator refreshing once on 401 (no loops),
 * - access token memory-only, refresh token in Keystore-backed storage.
 */
object ApiClient {
    /** Identifies the native app to the backend's browser-only checks; it does not authenticate. */
    private const val CLIENT_HEADER = "X-Pico-Client"
    private const val CLIENT_NAME = "android"

    private val refreshMutex = Mutex()
    @Volatile
    var onSessionExpired: (() -> Unit)? = null

    fun create(baseUrl: String, store: TokenStorage, refresher: TokenRefresher): OkHttpClient {
        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val token = store.accessToken
            val builder = original.newBuilder().header(CLIENT_HEADER, CLIENT_NAME)
            if (token != null && original.header("Authorization") == null) {
                builder.header("Authorization", "Bearer $token")
            }
            chain.proceed(builder.build())
        }

        val authenticator = object : Authenticator {
            private val refreshing = AtomicBoolean(false)

            override fun authenticate(route: Route?, response: Response): Request? {
                // Never loop: if the retry already carried a token and still failed, stop.
                if (responseCount(response) >= 2) {
                    expireSession(store)
                    return null
                }
                val newToken = runBlocking {
                    refreshMutex.withLock {
                        // Another thread may have refreshed while we waited.
                        val current = store.accessToken
                        val failedToken = response.request.header("Authorization")?.removePrefix("Bearer ")
                        if (current != null && current != failedToken) {
                            current
                        } else {
                            refreshing.set(true)
                            try {
                                refresher.refresh()?.also { store.accessToken = it }
                            } finally {
                                refreshing.set(false)
                            }
                        }
                    }
                } ?: run {
                    expireSession(store)
                    return null
                }
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
            }
        }

        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .authenticator(authenticator)
            .build()
    }

    private fun expireSession(store: TokenStorage) {
        store.clear()
        onSessionExpired?.invoke()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
