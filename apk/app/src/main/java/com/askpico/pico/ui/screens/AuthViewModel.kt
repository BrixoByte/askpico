package com.askpico.pico.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.askpico.pico.data.AuthError
import com.askpico.pico.data.AuthResult
import com.askpico.pico.data.SessionRepository
import com.askpico.pico.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val busy: Boolean = false,
    val error: AuthError? = null,
    val twoFactorStep: Boolean = false,
)

/** Auth screen logic: sign in/up, 2FA step, safe error codes only. */
class AuthViewModel(
    private val sessions: SessionRepository = AppContainer.instance.sessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun signIn(email: String, password: String) {
        if (_state.value.busy) return
        _state.value = AuthUiState(busy = true)
        viewModelScope.launch {
            when (val result = sessions.signIn(email, password)) {
                AuthResult.Success -> _state.value = AuthUiState()
                AuthResult.TwoFactorRequired -> _state.value = AuthUiState(twoFactorStep = true)
                is AuthResult.Failure -> _state.value = AuthUiState(error = result.error)
            }
        }
    }

    fun verifyTwoFactor(code: String) {
        if (_state.value.busy) return
        _state.value = _state.value.copy(busy = true, error = null)
        viewModelScope.launch {
            when (val result = sessions.verifyTwoFactor(code)) {
                AuthResult.Success -> _state.value = AuthUiState()
                AuthResult.TwoFactorRequired -> _state.value = AuthUiState(twoFactorStep = true)
                is AuthResult.Failure -> _state.value = AuthUiState(twoFactorStep = true, error = result.error)
            }
        }
    }

    fun signUp(name: String, email: String, password: String) {
        if (_state.value.busy) return
        _state.value = AuthUiState(busy = true)
        viewModelScope.launch {
            when (val result = sessions.signUp(name, email, password)) {
                AuthResult.Success -> _state.value = AuthUiState()
                AuthResult.TwoFactorRequired -> _state.value = AuthUiState(twoFactorStep = true)
                is AuthResult.Failure -> _state.value = AuthUiState(error = result.error)
            }
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }
}
