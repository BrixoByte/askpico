package com.askpico.pico.data

interface SettingsRepository {
    fun load(): AppSettings
    fun save(settings: AppSettings)
    fun reset()
}
