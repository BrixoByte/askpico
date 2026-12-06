package com.askpico.pico.voice

/**
 * Pure voice state machine — no Android dependencies, fully unit-testable (spec 5.1).
 *
 * States: Idle / NeedsSetup / Ready / Listening / Thinking / Speaking / Error.
 * Rules implemented here:
 * - one session at a time (a new hold cancels the current one),
 * - release ends listening and sends the turn,
 * - 10 s of silence while holding ends the turn,
 * - at most 2 automatic restarts of recognition, no loops,
 * - interrupting while Speaking returns to Idle within one transition.
 */
class VoiceStateMachine(
    private val maxRestarts: Int = 2,
    private val silenceTimeoutMs: Long = 10_000L,
    private val thinkingTimeoutMs: Long = 12_000L,
) {
    enum class State { IDLE, NEEDS_SETUP, READY, LISTENING, THINKING, SPEAKING, ERROR }

    sealed interface Effect {
        data object StartRecognition : Effect
        data object StopRecognitionAndSend : Effect
        data object CancelQuietly : Effect
        data object StopSpeaking : Effect
        data object ShowSetupCard : Effect
        data class ShowError(val reason: ErrorReason) : Effect
    }

    enum class ErrorReason { NETWORK, MIC_DENIED, NO_INTERNET, RECOGNIZER_FAILED, UNKNOWN }

    data class Snapshot(
        val state: State = State.IDLE,
        val restartsUsed: Int = 0,
        val heldSinceMs: Long = 0L,
        val thinkingSinceMs: Long = 0L,
    )

    var snapshot = Snapshot()
        private set

    /** The user starts holding. [nowMs] anchors the silence window. */
    fun onHoldStart(nowMs: Long, voiceReady: Boolean, micGranted: Boolean): List<Effect> {
        if (!micGranted) {
            snapshot = snapshot.copy(state = State.ERROR)
            return listOf(Effect.ShowError(ErrorReason.MIC_DENIED))
        }
        if (!voiceReady) {
            snapshot = snapshot.copy(state = State.NEEDS_SETUP)
            return listOf(Effect.ShowSetupCard)
        }
        snapshot = Snapshot(state = State.LISTENING, heldSinceMs = nowMs)
        return listOf(Effect.StartRecognition)
    }

    /** The user releases: send whatever was recognized. */
    fun onRelease(): List<Effect> {
        if (snapshot.state != State.LISTENING) return emptyList()
        snapshot = snapshot.copy(state = State.THINKING, thinkingSinceMs = 0L) // armed; anchored by the controller clock
        return listOf(Effect.StopRecognitionAndSend)
    }

    /** Recognition died without results; bounded automatic restarts, no loops. */
    fun onRecognizerError(nowMs: Long): List<Effect> {
        if (snapshot.state != State.LISTENING) return emptyList()
        return if (snapshot.restartsUsed < maxRestarts) {
            snapshot = snapshot.copy(restartsUsed = snapshot.restartsUsed + 1)
            listOf(Effect.StartRecognition)
        } else {
            snapshot = snapshot.copy(state = State.IDLE)
            listOf(Effect.CancelQuietly)
        }
    }

    /** Recognized speech while holding resets the silence window: the anchor is the last
     *  moment the user was heard, not the original hold start, so long continuous speech
     *  is never cut off. */
    fun onSpeechActivity(nowMs: Long) {
        if (snapshot.state == State.LISTENING) {
            snapshot = snapshot.copy(heldSinceMs = nowMs)
        }
    }

    /** True when the silence window elapsed while holding with no speech. */
    fun silenceExpired(nowMs: Long): Boolean =
        snapshot.state == State.LISTENING && nowMs - snapshot.heldSinceMs >= silenceTimeoutMs

    /** 10 s of silence while holding ends the turn (no error UI, no send). */
    fun onSilenceTimeout(): List<Effect> {
        if (snapshot.state != State.LISTENING) return emptyList()
        snapshot = snapshot.copy(state = State.IDLE)
        return listOf(Effect.CancelQuietly)
    }

    /** A final transcript arrived; the turn goes to the backend. */
    fun onFinalTranscript(): List<Effect> {
        if (snapshot.state != State.LISTENING) return emptyList()
        snapshot = snapshot.copy(state = State.THINKING)
        return listOf(Effect.StopRecognitionAndSend)
    }

    /** Anchors the thinking clock when the controller enters THINKING. */
    fun armThinking(nowMs: Long) {
        if (snapshot.state == State.THINKING && snapshot.thinkingSinceMs == 0L) {
            snapshot = snapshot.copy(thinkingSinceMs = nowMs)
        }
    }

    /**
     * THINKING failsafe: if neither a transcript nor the first speech arrives within the
     * bound, the machine cannot stay stuck — it surfaces a safe retry error (spec review).
     */
    fun thinkingExpired(nowMs: Long): Boolean =
        snapshot.state == State.THINKING && snapshot.thinkingSinceMs > 0L &&
            nowMs - snapshot.thinkingSinceMs >= thinkingTimeoutMs

    fun onThinkingTimeout(): List<Effect> {
        if (snapshot.state != State.THINKING) return emptyList()
        return onError(ErrorReason.UNKNOWN)
    }

    /** First speakable sentence is ready — the reply starts playing. */
    fun onSpeechStart(): List<Effect> {
        if (snapshot.state != State.THINKING) return emptyList()
        snapshot = snapshot.copy(state = State.SPEAKING)
        return emptyList()
    }

    /** Every sentence finished playing. */
    fun onSpeechEnd(): List<Effect> {
        if (snapshot.state != State.SPEAKING) return emptyList()
        snapshot = snapshot.copy(state = State.IDLE)
        return emptyList()
    }

    /** Tap during Speaking interrupts; the machine is idle in one transition (< 1 s by construction). */
    fun onInterrupt(): List<Effect> {
        return when (snapshot.state) {
            State.SPEAKING, State.THINKING, State.LISTENING -> {
                snapshot = snapshot.copy(state = State.IDLE)
                listOf(Effect.StopSpeaking, Effect.CancelQuietly)
            }
            else -> emptyList()
        }
    }

    fun onError(reason: ErrorReason): List<Effect> {
        snapshot = snapshot.copy(state = State.ERROR)
        return listOf(Effect.ShowError(reason))
    }

    /** Leaving the app ends listening and stops speaking. */
    fun onAppBackground(): List<Effect> = onInterrupt().ifEmpty {
        if (snapshot.state != State.IDLE) {
            snapshot = snapshot.copy(state = State.IDLE)
            listOf(Effect.StopSpeaking)
        } else emptyList()
    }

    /** Voice setup finished or was dismissed; the machine can listen again. */
    fun onSetupResolved(ready: Boolean): List<Effect> {
        if (snapshot.state != State.NEEDS_SETUP) return emptyList()
        snapshot = snapshot.copy(state = if (ready) State.READY else State.IDLE)
        return emptyList()
    }
}
