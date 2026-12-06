package com.askpico.pico.data

import android.content.Context

/** Local non-secret session flags that must survive process death. */
interface SessionPersistence {
    fun loadOnboardingDone(): Boolean
    fun saveOnboardingDone(done: Boolean)
    fun clear()
}

/** SharedPreferences backing store for remote-session flags; tokens remain in TokenStore. */
class LocalSessionPersistence(context: Context) : SessionPersistence {
    private val prefs = context.getSharedPreferences("remote_session", Context.MODE_PRIVATE)

    override fun loadOnboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    override fun saveOnboardingDone(done: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
