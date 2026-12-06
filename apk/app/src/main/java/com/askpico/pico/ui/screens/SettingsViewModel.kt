package com.askpico.pico.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.AppSettings
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.data.LocalSettingsRepository
import com.askpico.pico.data.SettingsRepository
import com.askpico.pico.data.VoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VoiceLanguage(val label: String, val tag: String)

/** Speak language (M26): en or ur, one at a time. Hindi/Arabic display users still pick one of these. */
val voiceLanguages = listOf(
    VoiceLanguage("English", "en-US"),
    VoiceLanguage("اردو", "ur-PK"),
)

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    private val _settings = MutableStateFlow(repository.load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        applyLocale(_settings.value.language)
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        repository.save(next)
        _settings.value = next
        // TODO(backend): Sync settings with the user-profile endpoint when the backend is available.
    }

    fun setLanguage(language: AppLanguage) {
        update { it.copy(language = language) }
        applyLocale(language)
    }

    fun setVoiceLanguage(tag: String) {
        update { it.copy(voiceLanguage = tag) }
        // Connected for real: the voice controller picks this up at the next hold.
        com.askpico.pico.di.AppContainer.instance.voiceController.speakLanguage = tag
    }

    fun setDisplayLanguage(tag: String) {
        update { it.copy(displayLanguage = tag) }
        // Picking a chat display language triggers the background model download (spec 3.9).
        com.askpico.pico.di.AppContainer.instance.translationManager.ensureModel(tag)
    }

    fun setTheme(theme: AppThemeOption) = update { it.copy(theme = theme) }
    fun setVoice(voice: VoiceOption) = update { it.copy(voice = voice) }
    fun setNotifications(enabled: Boolean) = update { it.copy(notificationsEnabled = enabled) }
    fun setHaptics(enabled: Boolean) = update { it.copy(hapticsEnabled = enabled) }
    fun setSoundEffects(enabled: Boolean) = update { it.copy(soundEffectsEnabled = enabled) }

    fun resetLocal() {
        repository.reset()
        _settings.value = AppSettings()
        applyLocale(AppLanguage.ENGLISH)
        // TODO(backend): Reset server-side preferences when account APIs exist.
    }

    private fun applyLocale(language: AppLanguage) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }

    class Factory(private val repository: SettingsRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(repository) as T
    }
}

@Composable
fun rememberSettingsViewModel(): SettingsViewModel {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) { LocalSettingsRepository(context) }
    val factory = remember(repository) { SettingsViewModel.Factory(repository) }
    return viewModel(factory = factory)
}
