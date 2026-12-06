package com.askpico.pico.data

import com.askpico.pico.di.AppContainer
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Compatibility facade so existing screens compile unchanged while the real implementations
 * live behind SessionRepository/ChatRepository interfaces (mock or remote, chosen in AppContainer).
 * New code should use the repositories through AppContainer directly.
 */
object MockRepository {
    private val container get() = AppContainer.instance
    private val sessionRepo get() = container.sessionRepository
    private val chatRepo get() = container.chatRepository

    val session: StateFlow<Session> get() = sessionRepo.session
    val conversations: StateFlow<List<Conversation>> get() = chatRepo.conversations

    fun testLogin(): Boolean = sessionRepo.testLogin()
    fun continueAsGuest() = sessionRepo.continueAsGuest()
    fun completeOnboarding(name: String) = sessionRepo.completeOnboarding(name)
    fun setPlan(plan: Plan) = sessionRepo.setPlan(plan)

    fun updateName(name: String) {
        container.appScope.launch { sessionRepo.updateName(name) }
    }

    fun updateEmail(email: String) {
        container.appScope.launch { sessionRepo.updateEmail(email) }
    }

    fun signOut() {
        container.appScope.launch { sessionRepo.signOut() }
    }

    fun deleteConversation(id: String) {
        container.appScope.launch { chatRepo.deleteConversation(id) }
    }

    fun markConversationRead(id: String) = chatRepo.markRead(id)

    fun createConversation(title: String, preview: String, language: AppLanguage): Conversation =
        chatRepo.createLocal(title, preview, language)

    fun clearConversations() {
        container.appScope.launch { chatRepo.clearConversations() }
    }
}
