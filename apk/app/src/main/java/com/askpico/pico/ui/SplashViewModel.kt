package com.askpico.pico.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.askpico.pico.data.MockRepository
import com.askpico.pico.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Shared startup readiness gate for the system splash. */
object SplashStartup {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    fun markReady() {
        _ready.value = true
    }

    fun resetForReplay() {
        _ready.value = false
    }
}

/** Reads the existing session/onboarding decision once for startup routing. */
class SplashViewModel : ViewModel() {
    private val _startDestination = MutableStateFlow<String?>(null)
    val startDestination: StateFlow<String?> = _startDestination.asStateFlow()

    init {
        viewModelScope.launch {
            // Silent sign-in: a stored refresh token restores the backend session (spec 6).
            runCatching { AppContainer.instance.sessionRepository.restoreSession() }
            val session = MockRepository.session.first()
            _startDestination.value = when {
                !session.isSignedIn && !session.isGuest -> Route.AUTH
                !session.onboardingDone -> Route.ONBOARDING
                else -> Route.HOME
            }
            SplashStartup.markReady()
        }
    }
}
