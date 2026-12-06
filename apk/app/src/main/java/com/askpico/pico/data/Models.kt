package com.askpico.pico.data

enum class Plan(val label: String) { GUEST("Guest"), GO("Go"), PRO("Pro") }

enum class ChatGroup { TODAY, YESTERDAY, MONDAY }

enum class ChatDirection { LTR, RTL }

/** Direction assigned to newly created chats from the app language active at creation time. */
fun directionForLanguage(language: AppLanguage): ChatDirection = when (language) {
    AppLanguage.URDU, AppLanguage.ARABIC -> ChatDirection.RTL
    AppLanguage.ENGLISH, AppLanguage.HINDI -> ChatDirection.LTR
}

/** Script-based fallback used for legacy/sample chats that predate stored direction. */
fun detectChatDirection(text: String): ChatDirection {
    var arabic = 0
    var latin = 0
    text.forEach { char ->
        when (Character.UnicodeScript.of(char.code)) {
            Character.UnicodeScript.ARABIC -> arabic++
            Character.UnicodeScript.LATIN -> latin++
            else -> Unit
        }
    }
    return if (arabic > latin) ChatDirection.RTL else ChatDirection.LTR
}

/** Date grouping for the history list: Today / Yesterday / weekday within 7 days / older. */
fun chatGroupFor(epochMillis: Long, now: Long = System.currentTimeMillis()): ChatGroup {
    val dayMillis = 24L * 60 * 60 * 1000
    val startOfToday = now - (now % dayMillis)
    return when {
        epochMillis >= startOfToday -> ChatGroup.TODAY
        epochMillis >= startOfToday - dayMillis -> ChatGroup.YESTERDAY
        else -> ChatGroup.MONDAY // weekday or older date; label rendering stays as designed
    }
}

enum class Mode(val label: String) { AUTO("Auto"), QUICK("Quick"), SMART("Smart"), DEEP("Deep") }

/** One section of a rich reply: a thumbnail, a bold title and lime-bulleted items. */
data class RichSection(val title: String, val items: List<String>, val imageUrl: String? = null)

data class Message(
    val fromUser: Boolean,
    val text: String,
    val time: String,
    val fromVoice: Boolean = false,
    val sections: List<RichSection> = emptyList(),
    val tip: String? = null,
    val id: String = "",
    val createdAt: Long = 0L,
    // Tool result image (QR code, compressed photo) shown with save/share buttons (spec 3.8).
    val imageUri: String? = null,
    val toolLabel: String? = null,
)

data class Conversation(
    val id: String,
    val title: String,
    val preview: String,
    val time: String,
    val group: ChatGroup,
    val unread: Boolean = false,
    val messages: List<Message> = emptyList(),
    val direction: ChatDirection = detectChatDirection((listOf(title, preview) + messages.map { it.text }).joinToString(" ")),
    val updatedAt: Long = 0L,
)

data class Session(
    val isSignedIn: Boolean = false,
    val isGuest: Boolean = false,
    val name: String = "",
    val email: String = "",
    val plan: Plan = Plan.GUEST,
    val onboardingDone: Boolean = false,
)
