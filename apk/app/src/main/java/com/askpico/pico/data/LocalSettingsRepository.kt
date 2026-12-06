package com.askpico.pico.data

import android.content.Context
import java.util.Locale

class LocalSettingsRepository(context: Context) : SettingsRepository {
    private val preferences = context.getSharedPreferences("pico_settings", Context.MODE_PRIVATE)

    init {
        // Remove keys belonging to settings rows deleted in the settings cleanup.
        preferences.edit()
            .remove("response_style")
            .remove("speech_speed")
            .remove("auto_voice_reply_enabled")
            .remove("memory_enabled")
            .apply()
    }

    fun registerChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {
        preferences.unregisterOnSharedPreferenceChangeListener(listener)
    }

    override fun load(): AppSettings = AppSettings(
        language = enumValue(preferences.getString("language", null), defaultLanguage()),
        voiceLanguage = preferences.getString("voice_language", null) ?: "en-US",
        displayLanguage = preferences.getString("display_language", null) ?: "en",
        theme = enumValue(preferences.getString("theme", null), AppThemeOption.SYSTEM),
        voice = enumValue(preferences.getString("voice", null), VoiceOption.PICO),
        notificationsEnabled = preferences.getBoolean("notifications_enabled", true),
        hapticsEnabled = preferences.getBoolean("haptics_enabled", true),
        soundEffectsEnabled = preferences.getBoolean("sound_effects_enabled", true),
    )

    override fun save(settings: AppSettings) {
        preferences.edit()
            .putString("language", settings.language.name)
            .putString("voice_language", settings.voiceLanguage)
            .putString("display_language", settings.displayLanguage)
            .putString("theme", settings.theme.name)
            .putString("voice", settings.voice.name)
            .putBoolean("notifications_enabled", settings.notificationsEnabled)
            .putBoolean("haptics_enabled", settings.hapticsEnabled)
            .putBoolean("sound_effects_enabled", settings.soundEffectsEnabled)
            .apply()
    }

    override fun reset() {
        preferences.edit().clear().apply()
    }

    private fun defaultLanguage(): AppLanguage = when (Locale.getDefault().language) {
        "ur" -> AppLanguage.URDU
        "hi" -> AppLanguage.HINDI
        "ar" -> AppLanguage.ARABIC
        else -> AppLanguage.ENGLISH
    }

    private inline fun <reified T : Enum<T>> enumValue(saved: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == saved } ?: fallback
}
