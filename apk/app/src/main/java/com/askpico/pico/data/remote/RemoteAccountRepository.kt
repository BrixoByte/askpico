package com.askpico.pico.data.remote

import com.askpico.pico.data.AccountRepository
import com.askpico.pico.data.net.ApiRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Backend account operations. Routes marked in ApiRoutes: several are ASSUMPTIONS
 * (spec: account endpoints need verification against the fork). TODO(backend).
 * Failures surface as false; the UI shows a safe generic message.
 */
class RemoteAccountRepository(
    private val baseUrl: String,
    private val http: OkHttpClient,
) : AccountRepository {
    private val json = "application/json; charset=utf-8".toMediaType()

    override suspend fun updateName(name: String): Boolean = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("name", name.trim()) }.toString()
        val request = Request.Builder().url(baseUrl + ApiRoutes.UPDATE_PROFILE).patch(payload.toRequestBody(json)).build()
        runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    override suspend fun changeEmail(email: String, currentPassword: String): Boolean =
        // VERIFIED two-step flow: this only requests the emailed confirmation link.
        post(ApiRoutes.EMAIL_CHANGE, buildJsonObject { put("newEmail", email); put("currentPassword", currentPassword) }.toString())

    override suspend fun changePassword(currentPassword: String, newPassword: String): Boolean =
        post(ApiRoutes.PASSWORD_CHANGE, buildJsonObject { put("currentPassword", currentPassword); put("newPassword", newPassword) }.toString())

    override suspend fun deleteAccount(): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl + ApiRoutes.DELETE_ACCOUNT).delete().build()
        runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
    }

    private suspend fun post(route: String, payload: String): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl + route).post(payload.toRequestBody(json)).build()
        runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
    }
}
