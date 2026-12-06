package com.askpico.pico.data.remote

import com.askpico.pico.data.MemoryItem
import com.askpico.pico.data.MemoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Memory sync against the fork's built-in memory API (/api/memories, FINAL-PLAN §8).
 * The local list stays the source the UI reads so sheets never block on the network;
 * server calls fire in the background and a refresh re-pulls the truth.
 */
class RemoteMemoryRepository(
    private val baseUrl: String,
    private val http: OkHttpClient,
    private val scope: CoroutineScope,
) : MemoryRepository {
    private val json = "application/json; charset=utf-8".toMediaType()
    private val parser = Json { ignoreUnknownKeys = true }
    private val _memories = MutableStateFlow<List<MemoryItem>>(emptyList())
    override val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    init {
        scope.launch { refresh() }
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl + "/api/memories").get().build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use
                val body = response.body?.string() ?: return@use
                val list = parser.parseToJsonElement(body).jsonObject["memories"]?.jsonArray.orEmpty()
                val items = list.mapNotNull { element ->
                    val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
                    val key = obj["key"]?.jsonPrimitive?.content ?: obj["_id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val value = obj["value"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val updatedAt = obj["updated_at"]?.jsonPrimitive?.content
                    MemoryItem(id = key, text = value, date = formatDate(updatedAt))
                }
                _memories.value = items
            }
        }
    }

    override fun delete(id: String): MemoryItem? {
        val item = _memories.value.firstOrNull { it.id == id } ?: return null
        _memories.value = _memories.value.filterNot { it.id == id }
        scope.launch(Dispatchers.IO) {
            val encoded = java.net.URLEncoder.encode(id, "UTF-8")
            val request = Request.Builder().url("$baseUrl/api/memories/$encoded").delete().build()
            runCatching { http.newCall(request).execute().use { it.isSuccessful } }
        }
        return item
    }

    override fun restore(item: MemoryItem) {
        if (_memories.value.none { it.id == item.id }) {
            _memories.value = listOf(item) + _memories.value
        }
        scope.launch(Dispatchers.IO) {
            val payload = buildJsonObject { put("key", item.id); put("value", item.text) }.toString()
            val request = Request.Builder().url("$baseUrl/api/memories").post(payload.toRequestBody(json)).build()
            runCatching { http.newCall(request).execute().use { it.isSuccessful } }
        }
    }

    override fun clear() {
        val keys = _memories.value.map { it.id }
        _memories.value = emptyList()
        scope.launch(Dispatchers.IO) {
            keys.forEach { key ->
                val encoded = java.net.URLEncoder.encode(key, "UTF-8")
                val request = Request.Builder().url("$baseUrl/api/memories/$encoded").delete().build()
                runCatching { http.newCall(request).execute().use { it.isSuccessful } }
            }
        }
    }

    private fun formatDate(iso: String?): String {
        if (iso == null) return ""
        val parsed = runCatching {
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).parse(iso.take(19))
        }.getOrNull() ?: return ""
        return "Saved " + SimpleDateFormat("d MMM", Locale.US).format(Date(parsed.time))
    }
}
