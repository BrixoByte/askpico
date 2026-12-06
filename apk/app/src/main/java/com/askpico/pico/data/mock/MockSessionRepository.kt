package com.askpico.pico.data.mock

import com.askpico.pico.BuildConfig
import com.askpico.pico.data.AuthResult
import com.askpico.pico.data.Plan
import com.askpico.pico.data.Session
import com.askpico.pico.data.SessionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Offline fake session: realistic demo data, no network. Used when USE_MOCK_BACKEND is on.
 * The demo session persists in plain app-private prefs so it survives process death —
 * demo data only, no tokens or secrets ever live here.
 */
class MockSessionRepository(context: android.content.Context? = null) : SessionRepository {
    private val prefs = context?.getSharedPreferences("mock_session", android.content.Context.MODE_PRIVATE)
    private val _session = MutableStateFlow(Session())
    override val session: StateFlow<Session> = _session.asStateFlow()

    private fun persist() {
        val current = _session.value
        prefs?.edit()?.apply {
            putBoolean("signed_in", current.isSignedIn)
            putBoolean("guest", current.isGuest)
            putString("name", current.name)
            putString("email", current.email)
            putString("plan", current.plan.name)
            putBoolean("onboarding_done", current.onboardingDone)
            apply()
        }
    }

    override suspend fun restoreSession(): Boolean {
        val store = prefs ?: return false
        val signedIn = store.getBoolean("signed_in", false)
        val guest = store.getBoolean("guest", false)
        if (!signedIn && !guest) return false
        _session.value = Session(
            isSignedIn = signedIn,
            isGuest = guest,
            name = store.getString("name", "") ?: "",
            email = store.getString("email", "") ?: "",
            plan = runCatching { Plan.valueOf(store.getString("plan", Plan.GUEST.name) ?: Plan.GUEST.name) }.getOrDefault(Plan.GUEST),
            onboardingDone = store.getBoolean("onboarding_done", false),
        )
        return true
    }

    override suspend fun signIn(email: String, password: String): AuthResult {
        delay(600)
        // Demo behaviour: any non-empty credentials sign in locally.
        return if (email.isNotBlank() && password.isNotBlank()) {
            _session.value = Session(isSignedIn = true, name = email.substringBefore('@'), email = email, plan = Plan.GO)
            persist()
            AuthResult.Success
        } else {
            AuthResult.Failure(com.askpico.pico.data.AuthError.INVALID_CREDENTIALS)
        }
    }

    override suspend fun verifyTwoFactor(code: String): AuthResult = AuthResult.Success

    override suspend fun signUp(name: String, email: String, password: String): AuthResult {
        delay(700)
        return if (email.isNotBlank() && password.length >= 8) {
            _session.value = Session(isSignedIn = true, name = name.ifBlank { email.substringBefore('@') }, email = email, plan = Plan.GO)
            persist()
            AuthResult.Success
        } else {
            AuthResult.Failure(com.askpico.pico.data.AuthError.WEAK_PASSWORD)
        }
    }

    override fun continueAsGuest() {
        _session.value = Session(isGuest = true, name = "Guest", plan = Plan.GUEST)
        persist()
    }

    override suspend fun signOut() {
        _session.value = Session()
        persist()
    }

    override fun completeOnboarding(name: String) {
        _session.value = _session.value.copy(name = name.ifBlank { _session.value.name }, onboardingDone = true)
        persist()
    }

    override suspend fun updateName(name: String): Boolean {
        _session.value = _session.value.copy(name = name)
        persist()
        return true
    }

    override suspend fun updateEmail(email: String): Boolean {
        _session.value = _session.value.copy(email = email)
        persist()
        return true
    }

    override fun setPlan(plan: Plan) {
        _session.value = _session.value.copy(plan = plan)
        persist()
    }

    override fun testLogin(): Boolean {
        if (!BuildConfig.TEST_LOGIN) return false
        _session.value = Session(isSignedIn = true, name = "Ali", email = "ali@example.com", plan = Plan.GO)
        persist()
        return true
    }
}
