package com.askpico.pico.data

enum class AppLanguage(val label: String, val tag: String) {
    ENGLISH("English", "en"),
    URDU("اردو", "ur"),
    HINDI("हिन्दी", "hi"),
    ARABIC("العربية", "ar"),
}

enum class AppThemeOption(val label: String) { DARK("Dark"), SYSTEM("System"), LIGHT("Light") }
enum class VoiceOption(val label: String) { PICO("Pico"), CALM("Calm"), BRIGHT("Bright") }

data class AppSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val voiceLanguage: String = "en-US",
    // Chat display language (spec M24): translation target, independent of UI and voice.
    val displayLanguage: String = "en",
    val theme: AppThemeOption = AppThemeOption.SYSTEM,
    val voice: VoiceOption = VoiceOption.PICO,
    val notificationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundEffectsEnabled: Boolean = true,
)
