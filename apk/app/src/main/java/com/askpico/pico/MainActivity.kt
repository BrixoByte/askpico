package com.askpico.pico

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.data.LocalSettingsRepository
import com.askpico.pico.data.PicoNotifications
import com.askpico.pico.ui.SplashStartup
import com.askpico.pico.ui.PicoRoot
import com.askpico.pico.ui.SplashViewModel
import com.askpico.pico.ui.theme.PicoTheme

class MainActivity : AppCompatActivity() {
    private val splashViewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val startedAt = android.os.SystemClock.elapsedRealtime()
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition {
            !SplashStartup.ready.value && android.os.SystemClock.elapsedRealtime() - startedAt < 1000L
        }
        splashScreen.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        splashViewModel.startDestination.value
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        PicoTask.capture(this)
        val language = LocalSettingsRepository(applicationContext).load().language
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
        PicoNotifications.refreshChannels(applicationContext)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current.applicationContext
            val repository = remember(context) { LocalSettingsRepository(context) }
            var themeMode by remember { mutableStateOf(repository.load().theme) }
            DisposableEffect(repository) {
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "theme") themeMode = repository.load().theme
                }
                repository.registerChangeListener(listener)
                onDispose { repository.unregisterChangeListener(listener) }
            }
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) {
                AppThemeOption.DARK -> true
                AppThemeOption.LIGHT -> false
                AppThemeOption.SYSTEM -> systemDark
            }
            SideEffect {
                AppCompatDelegate.setDefaultNightMode(
                    when (themeMode) {
                        AppThemeOption.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                        AppThemeOption.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                        AppThemeOption.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    },
                )
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            PicoTheme(themeMode = themeMode) {
                PicoRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        PicoTask.capture(this)
    }

    override fun onPause() {
        PicoTask.backgrounded()
        super.onPause()
    }
}
