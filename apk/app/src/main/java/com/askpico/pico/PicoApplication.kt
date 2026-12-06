package com.askpico.pico

import android.app.Application
import com.askpico.pico.di.AppContainer

class PicoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.install(this)
    }
}
