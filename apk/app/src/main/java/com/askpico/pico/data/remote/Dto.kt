package com.askpico.pico.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val apiJson = Json { ignoreUnknownKeys = true }

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(val email: String, val password: String, val confirm_password: String, val name: String)

/** Login/refresh success: {token, user}. 2FA pending: {twoFAPending: true, tempToken}. VERIFIED shape. */
@Serializable
data class LoginResponse(
    val token: String? = null,
    val user: UserDto? = null,
    val twoFAPending: Boolean = false,
    val tempToken: String? = null,
)

@Serializable
data class UserDto(
    val id: String? = null,
    val _id: String? = null,
    val name: String? = null,
    val username: String? = null,
    val email: String? = null,
)

@Serializable
data class ErrorResponse(val message: String? = null)

/** Conversation list item. ASSUMPTION: LibreChat shape; extra keys ignored. TODO(backend): confirm field names. */
@Serializable
data class ConvoDto(
    val conversationId: String? = null,
    val title: String? = null,
    val updatedAt: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class ConvoListResponse(val conversations: List<ConvoDto> = emptyList())

/** Transcript message. ASSUMPTION: LibreChat message shape. TODO(backend): confirm. */
@Serializable
data class MessageDto(
    val messageId: String? = null,
    val text: String? = null,
    val isCreatedByUser: Boolean = false,
    val createdAt: String? = null,
    val parentMessageId: String? = null,
)

@Serializable
data class PasswordResetRequest(val email: String)

@Serializable
data class TwoFactorLoginRequest(val tempToken: String, val token: String)

@Serializable
data class RenameRequest(val title: String)

@Serializable
data class VerifyPurchaseRequest(val purchaseToken: String, val productId: String)

@Serializable
data class VerifyPurchaseResponse(val ok: Boolean = false, val plan: String? = null)

@Serializable
data class BugReportRequest(
    val message: String,
    val deviceModel: String,
    val androidVersion: String,
    val appVersion: String,
)
