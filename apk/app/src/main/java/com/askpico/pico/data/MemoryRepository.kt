package com.askpico.pico.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MemoryItem(val id: String, val text: String, val date: String)

interface MemoryRepository {
    val memories: StateFlow<List<MemoryItem>>
    fun delete(id: String): MemoryItem?
    fun restore(item: MemoryItem)
    fun clear()
}

/** Local fake memory store. It is shared so Account and Memory always modify the same source. */
object LocalMemoryRepository : MemoryRepository {
    private val initial = listOf(
        MemoryItem("1", "Ali prefers short, practical answers unless he asks for detail.", "Saved 3 Dec"),
        MemoryItem("2", "Ali is learning Android development with Kotlin and Jetpack Compose.", "Saved 4 Dec"),
        MemoryItem("3", "Ali often asks for UI text in simple wording.", "Saved 5 Dec"),
        MemoryItem("4", "Ali likes dark interfaces with lime accents.", "Saved 6 Dec"),
        MemoryItem("5", "Ali usually works on Pico in the evening.", "Saved 7 Dec"),
        MemoryItem("6", "Ali wants Urdu support to feel natural, not translated word by word.", "Saved 8 Dec"),
    )
    private val _memories = MutableStateFlow(initial)
    override val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    override fun delete(id: String): MemoryItem? {
        val item = _memories.value.firstOrNull { it.id == id } ?: return null
        _memories.value = _memories.value.filterNot { it.id == id }
        // TODO(backend): Delete this memory on the server when memory sync exists.
        return item
    }

    override fun restore(item: MemoryItem) {
        if (_memories.value.none { it.id == item.id }) _memories.value = listOf(item) + _memories.value
    }

    override fun clear() {
        _memories.value = emptyList()
        // TODO(backend): Clear server-side memories when account APIs exist.
    }
}
