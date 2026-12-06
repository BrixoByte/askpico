package com.askpico.pico.data.remote

import android.os.Build
import com.askpico.pico.BuildConfig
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
 * Help-form upload (FINAL-PLAN §13.12): what the user wrote plus device metadata.
 * Never includes message text unless the user typed it. In mock mode reports are
 * dropped quietly so offline demos behave as if sent.
 */
class BugReportSender(
    private val baseUrl: String,
    private val http: OkHttpClient,
) {
    /** Returns true when the report reached the server (or mock mode pretends it did). */
    suspend fun send(text: String, kind: String): Boolean {
        if (BuildConfig.USE_MOCK_BACKEND) return true
        return withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("text", text.trim().take(4000))
                put("kind", kind)
                put("platform", "android")
                put("deviceModel", Build.MODEL ?: "")
                put("osVersion", "Android " + (Build.VERSION.RELEASE ?: "") + " (SDK " + Build.VERSION.SDK_INT + ")")
                put("appVersion", BuildConfig.VERSION_NAME)
            }.toString()
            val request = Request.Builder()
                .url(baseUrl + ApiRoutes.BUG_REPORT)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            runCatching { http.newCall(request).execute().use { it.isSuccessful } }.getOrDefault(false)
        }
    }
}
