package com.askpico.pico.data.remote

import com.askpico.pico.data.AuthRepository
import com.askpico.pico.data.net.ApiRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Password reset against the verified fork route /api/auth/requestPasswordReset. */
class RemoteAuthRepository(
    private val baseUrl: String,
    private val http: OkHttpClient,
) : AuthRepository {
    private val json = "application/json; charset=utf-8".toMediaType()

    override suspend fun sendPasswordReset(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        val payload = apiJson.encodeToString(PasswordResetRequest.serializer(), PasswordResetRequest(email.trim()))
        val request = Request.Builder().url(baseUrl + ApiRoutes.REQUEST_PASSWORD_RESET).post(payload.toRequestBody(json)).build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (response.isSuccessful) Result.success(Unit)
                else Result.failure(Exception("reset failed: ${response.code}"))
            }
        }.getOrElse { Result.failure(it) }
    }
}
