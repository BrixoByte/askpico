package com.askpico.pico.di

import android.content.Context
import android.util.Log
import com.askpico.pico.BuildConfig
import com.askpico.pico.data.ChatRepository
import com.askpico.pico.data.SessionRepository
import com.askpico.pico.data.mock.MockChatRepository
import com.askpico.pico.data.mock.MockSessionRepository
import com.askpico.pico.data.net.ApiClient
import com.askpico.pico.data.net.CookieTokenRefresher
import com.askpico.pico.data.net.TokenStore
import com.askpico.pico.data.remote.RemoteChatRepository
import com.askpico.pico.data.remote.RemoteSessionRepository
import com.askpico.pico.voice.VoiceController
import com.askpico.pico.translate.TranslationManager
import com.askpico.pico.data.billing.BillingRepository
import com.askpico.pico.data.AccountRepository
import com.askpico.pico.data.LocalSessionPersistence
import com.askpico.pico.data.remote.RemoteAccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual service locator (no Hilt). Created once in PicoApplication.
 * Mock vs remote is chosen by BuildConfig.USE_MOCK_BACKEND so the app can demo offline.
 */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val tokenStore = TokenStore(context.applicationContext)
    private val baseUrl = BuildConfig.API_BASE_URL.trimEnd('/')
    private val refresher = CookieTokenRefresher(baseUrl, tokenStore)
    val http = ApiClient.create(baseUrl, tokenStore, refresher)
    val apiBaseUrl: String = baseUrl

    val sessionRepository: SessionRepository =
        if (BuildConfig.USE_MOCK_BACKEND) MockSessionRepository(context.applicationContext) else RemoteSessionRepository(
            baseUrl,
            http,
            tokenStore,
            appScope,
            persistence = LocalSessionPersistence(context.applicationContext),
        )
    val chatRepository: ChatRepository =
        if (BuildConfig.USE_MOCK_BACKEND) MockChatRepository() else RemoteChatRepository(
            baseUrl,
            http,
            context.applicationContext,
            appScope,
            autoRefresh = false,
            debugLog = { message -> Log.i("PicoGen", message) },
        )

    /** Single voice session owner for the whole app (spec 5.1). */
    val voiceController: VoiceController by lazy {
        VoiceController(context.applicationContext, appScope, chatRepository)
    }

    /** Display translation (spec 3.9): chat display language, never voice, never blocking. */
    val translationManager: TranslationManager by lazy { TranslationManager(context.applicationContext) }

    /** Play Billing wrapper; plan activates only after backend verification. */
    val billing: BillingRepository by lazy {
        BillingRepository(context.applicationContext, baseUrl, http, appScope)
    }

    /** Account operations: mock simulates latency, remote calls the verified/assumed routes. */
    val accountRepository: AccountRepository by lazy {
        if (BuildConfig.USE_MOCK_BACKEND) com.askpico.pico.data.LocalAccountRepository()
        else RemoteAccountRepository(baseUrl, http)
    }

    /** Memory sync: remote hits the fork's built-in memory API, mock stays local. */
    val memoryRepository: com.askpico.pico.data.MemoryRepository by lazy {
        if (BuildConfig.USE_MOCK_BACKEND) com.askpico.pico.data.LocalMemoryRepository
        else com.askpico.pico.data.remote.RemoteMemoryRepository(baseUrl, http, appScope)
    }

    /** Help-form bug/feedback upload (FINAL-PLAN §13.12). */
    val bugReports: com.askpico.pico.data.remote.BugReportSender by lazy {
        com.askpico.pico.data.remote.BugReportSender(baseUrl, http)
    }

    /** Password reset: /api/auth/requestPasswordReset is VERIFIED in the fork. */
    val authRepository: com.askpico.pico.data.AuthRepository by lazy {
        if (BuildConfig.USE_MOCK_BACKEND) com.askpico.pico.data.LocalAuthRepository()
        else com.askpico.pico.data.remote.RemoteAuthRepository(baseUrl, http)
    }

    companion object {
        @Volatile
        lateinit var instance: AppContainer
            private set

        fun install(context: Context) {
            if (!::instance.isInitialized) instance = AppContainer(context)
        }
    }
}
