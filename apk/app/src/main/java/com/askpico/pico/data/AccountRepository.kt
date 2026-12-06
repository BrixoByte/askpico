package com.askpico.pico.data

import kotlinx.coroutines.delay

interface AccountRepository {
    suspend fun updateName(name: String): Boolean
    suspend fun changeEmail(email: String, currentPassword: String): Boolean
    suspend fun changePassword(currentPassword: String, newPassword: String): Boolean
    suspend fun deleteAccount(): Boolean
}

/** Fake local implementation that simulates network latency until real account APIs exist. */
class LocalAccountRepository : AccountRepository {
    override suspend fun updateName(name: String): Boolean {
        delay(650)
        // TODO(backend): PATCH /account/profile with the new display name.
        return true
    }

    override suspend fun changeEmail(email: String, currentPassword: String): Boolean {
        delay(750)
        // TODO(backend): POST /account/email/change with reauthentication.
        return true
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Boolean {
        delay(750)
        // TODO(backend): POST /account/password/change and rotate the session token.
        return true
    }

    override suspend fun deleteAccount(): Boolean {
        delay(850)
        // TODO(backend): DELETE /account after backend deletion is implemented.
        return true
    }
}
