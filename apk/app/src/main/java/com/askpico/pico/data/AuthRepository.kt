package com.askpico.pico.data

import kotlinx.coroutines.delay

/** UI-facing auth operations. */
interface AuthRepository {
    suspend fun sendPasswordReset(email: String): Result<Unit>
}

/** Local fake that succeeds after a short delay until the backend exists. */
class LocalAuthRepository : AuthRepository {
    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        delay(700)
        // TODO(backend): request a real password-reset email.
        return Result.success(Unit)
    }
}
