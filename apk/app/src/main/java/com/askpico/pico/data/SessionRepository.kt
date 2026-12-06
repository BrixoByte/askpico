package com.askpico.pico.data

import kotlinx.coroutines.flow.StateFlow

/** Stable error codes mapped to localized messages in the UI. Never raw server text. */
enum class AuthError {
    INVALID_CREDENTIALS,
    EMAIL_IN_USE,
    WEAK_PASSWORD,
    NETWORK,
    SERVER,
    UNKNOWN,
}

sealed interface AuthResult {
    data object Success : AuthResult
    data object TwoFactorRequired : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}

/** UI-facing session operations. Implemented by MockSessionRepository or RemoteSessionRepository. */
interface SessionRepository {
    val session: StateFlow<Session>

    suspend fun restoreSession(): Boolean
    suspend fun signIn(email: String, password: String): AuthResult
    suspend fun verifyTwoFactor(code: String): AuthResult
    suspend fun signUp(name: String, email: String, password: String): AuthResult
    fun continueAsGuest()
    suspend fun signOut()
    fun completeOnboarding(name: String)
    suspend fun updateName(name: String): Boolean
    suspend fun updateEmail(email: String): Boolean
    fun setPlan(plan: Plan)

    /** Debug-only local sign-in without credentials. Returns false in release builds. */
    fun testLogin(): Boolean
}
