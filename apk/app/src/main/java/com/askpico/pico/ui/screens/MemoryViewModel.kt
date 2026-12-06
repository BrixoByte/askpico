package com.askpico.pico.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.askpico.pico.data.LocalMemoryRepository
import com.askpico.pico.data.MemoryItem
import com.askpico.pico.data.MemoryRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MemoryUiState(
    val loading: Boolean = true,
    val error: Boolean = false,
)

class MemoryViewModel(private val repository: MemoryRepository) : ViewModel() {
    val memories = repository.memories
    private val _state = MutableStateFlow(MemoryUiState())
    val state: StateFlow<MemoryUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = MemoryUiState(loading = true)
            val remote = repository as? com.askpico.pico.data.remote.RemoteMemoryRepository
            remote?.refresh()
            _state.value = MemoryUiState(loading = false)
        }
    }

    fun delete(id: String): MemoryItem? = repository.delete(id)
    fun restore(item: MemoryItem) = repository.restore(item)

    class Factory(private val repository: MemoryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MemoryViewModel(repository) as T
    }
}

@Composable
fun rememberMemoryViewModel(): MemoryViewModel {
    val repository = remember { com.askpico.pico.di.AppContainer.instance.memoryRepository }
    val factory = remember(repository) { MemoryViewModel.Factory(repository) }
    return viewModel(factory = factory)
}
