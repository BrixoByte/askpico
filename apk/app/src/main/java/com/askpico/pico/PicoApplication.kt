package com.askpico.pico

import android.app.Application
import com.askpico.pico.di.AppContainer

class PicoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.install(this)
        // Probe once in the background whether this device's recognizer honors
        // EXTRA_AUDIO_SOURCE; the verdict decides the voice capture pipeline.
        val probe = com.askpico.pico.voice.InjectionSelfTest(this)
        if (probe.cachedResult() == com.askpico.pico.voice.InjectionSelfTest.Result.UNKNOWN) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                probe.run {}
            }, 3000)
        }
    }
}
