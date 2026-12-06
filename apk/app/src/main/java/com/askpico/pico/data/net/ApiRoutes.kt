package com.askpico.pico.data.net

/**
 * Every backend route the app calls, in one place.
 *
 * Base URL comes from BuildConfig.API_BASE_URL (https://api.askpico.app, a LibreChat fork).
 * Routes marked VERIFIED were read directly from the fork's source (the route files under
 * api/server/routes and packages/api/src/auth). Routes marked ASSUMPTION follow the standard LibreChat shape
 * but must be confirmed against the running deployment before release.
 */
object ApiRoutes {
    // --- Auth (VERIFIED in api/server/routes/auth.js + packages/api/src/auth/login.ts) ---
    const val LOGIN = "/api/auth/login" // POST {email,password} -> 200 {token,user} | {twoFAPending,tempToken} | 401/400
    const val REGISTER = "/api/auth/register" // POST {email,password,name,confirm_password}
    const val REFRESH = "/api/auth/refresh" // POST, refresh cookie -> {token,user} | 401
    const val LOGOUT = "/api/auth/logout" // POST, requires auth
    const val REQUEST_PASSWORD_RESET = "/api/auth/requestPasswordReset" // POST {email}
    const val TWO_FA_LOGIN = "/api/auth/2fa/verify-temp" // VERIFIED: POST {tempToken,token} or {tempToken,backupCode} -> {token,user}

    // --- User / account ---
    const val USER = "/api/user" // VERIFIED: GET profile
    const val DELETE_ACCOUNT = "/api/user/delete" // VERIFIED: DELETE, requires auth
    const val UPDATE_PROFILE = "/api/user/profile" // VERIFIED: PATCH {name} — added to the fork for mobile (packages/api/src/user/profile.ts)
    const val PASSWORD_CHANGE = "/api/user/password/change" // VERIFIED: POST {currentPassword,newPassword} — added to the fork for mobile
    const val EMAIL_CHANGE = "/api/user/email/change" // VERIFIED: POST {newEmail,currentPassword}; confirmation happens through emailed link

    // --- Conversations (VERIFIED list/delete exist in api/server/routes/convos.js) ---
    const val CONVOS = "/api/convos" // VERIFIED: GET list with limit/cursor; DELETE / deletes one via body, DELETE /all clears all
    const val CONVO_UPDATE = "/api/convos/update" // VERIFIED: POST {arg:{conversationId,title}}
    const val CONVO_DELETE = "/api/convos/" // VERIFIED: DELETE {arg:{conversationId}}
    const val CONVO_SEEN = "/api/convos/seen" // VERIFIED: POST {arg:{conversationId,lastResponseAt?}}
    fun convo(id: String) = "/api/convos/$id" // VERIFIED: GET one conversation only; mutations use CONVO_UPDATE/CONVO_DELETE

    // --- Messages (VERIFIED in api/server/routes/messages.js) ---
    fun messages(conversationId: String) = "/api/messages/$conversationId" // GET transcript. Payload shape ASSUMPTION.

    // --- Generation stream ---
    // ASSUMPTION: POST /api/agents/chat or /api/ask with SSE response. The fork streams with a
    // generation protocol; the exact endpoint + event envelope needs verification.
    // Isolated inside GenerationClient so only that file changes when confirmed. TODO(backend).
    const val GENERATION = "/api/agents/chat"

    // --- Billing ---
    // ASSUMPTION: new endpoint for Play purchase verification, spec O3a. TODO(backend): does not exist yet.
    const val VERIFY_PURCHASE = "/api/billing/googleplay/verify"

    // --- Bug report ---
    // ASSUMPTION: POST feedback. TODO(backend): confirm or replace with email fallback.
    const val BUG_REPORT = "/api/feedback/bug"
}
