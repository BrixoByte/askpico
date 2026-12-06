package com.askpico.pico.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.ChatRepository
import com.askpico.pico.data.StreamEvent
import com.askpico.pico.tools.ToolKeywords
import com.askpico.pico.tools.NativeAction
import com.askpico.pico.tools.NativeIntentParser
import com.askpico.pico.tools.NativeIntents
import com.askpico.pico.PicoTask
import com.askpico.pico.tools.ClockTimerController
import com.askpico.pico.tools.UnitConverter
import com.askpico.pico.tools.QrTool
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the mic and TTS for one voice session at a time (spec 5.1).
 * The pure transitions live in [VoiceStateMachine]; this class applies their effects
 * to Android engines and wires streaming sentences into speech.
 *
 * Speak language: en or ur, one at a time (M26) — chosen in onboarding/Settings,
 * stored as a BCP-47 tag. Recognition and the sentence-level TTS language follow it.
 */
class VoiceController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val chat: ChatRepository,
    private val machine: VoiceStateMachine = VoiceStateMachine(),
) {
    data class Ui(
        val state: VoiceStateMachine.State = VoiceStateMachine.State.IDLE,
        val partialTranscript: String = "",
        val amplitude: Float = 0f,
        val error: VoiceStateMachine.ErrorReason? = null,
        val speakingProgress: Float = 0f,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()

    /** Speak language as a BCP-47 tag: en-US or ur-PK (M26). */
    var speakLanguage: String = "en-US"

    /** App language at hold time: decides the direction of locally created chats. */
    var chatLanguage: AppLanguage = AppLanguage.ENGLISH

    private var stt: SttEngine? = null
    private var tts: TtsEngine? = null
    private val handler = Handler(Looper.getMainLooper())
    private var silenceWatch: Runnable? = null
    private var thinkingWatch: Runnable? = null
    private var streamJob: Job? = null
    private var finalTranscript: String? = null
    private var lastVoiceReadyCheck: TtsEngine.VoiceStatus? = null
    private val sentencer = Sentencer()

    /** Conversation continuity: null means the next completed turn starts a new chat. */
    var activeConversationId: String? = null
        private set

    /** Home "new chat" armed state: next hold creates a fresh conversation. */
    fun armNewChat() {
        activeConversationId = null
    }

    fun init() {
        if (tts == null) {
            tts = TtsEngine(context, object : TtsEngine.Listener {
                override fun onReady() {
                    lastVoiceReadyCheck = tts?.status()
                }
                override fun onSentenceDone(sentenceId: String) = onSentenceDone()
                override fun onError() {
                    apply(machine.onError(VoiceStateMachine.ErrorReason.UNKNOWN))
                }
            })
        }
    }

    fun voiceStatus(): TtsEngine.VoiceStatus = tts?.status() ?: TtsEngine.VoiceStatus()

    // --- Interaction (spec 5.2) ---

    /** Press-and-hold anywhere on Home starts listening (navbar/top bar excluded by the UI). */
    fun onHoldStart(micGranted: Boolean) {
        cancelNativeAction(speak = false)
        init()
        val status = voiceStatus()
        // Input must not wait for asynchronous TTS initialization. Only a known-missing Urdu
        // voice blocks with the setup card; English/output problems are handled after the reply.
        val voiceReady = when {
            speakLanguage.startsWith("ur") && status.engineReady && !status.urduOffline -> false
            else -> true
        }
        val effects = machine.onHoldStart(System.currentTimeMillis(), voiceReady = voiceReady, micGranted = micGranted)
        finalTranscript = null
        apply(effects)
        if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) scheduleSilenceWatch()
    }

    fun onRelease() {
        silenceWatch?.let { handler.removeCallbacks(it) }
        val effects = machine.onRelease()
        machine.armThinking(System.currentTimeMillis())
        apply(effects)
        scheduleThinkingWatch()
    }

    /** Tap the mascot while speaking: interrupt within one transition (spec 5.2). */
    fun onInterrupt() {
        cancelThinkingWatch()
        apply(machine.onInterrupt())
    }

    fun onAppBackground() {
        silenceWatch?.let { handler.removeCallbacks(it) }
        streamJob?.cancel()
        stt?.cancel()
        apply(machine.onAppBackground())
    }

    fun onSetupResolved(ready: Boolean) {
        apply(machine.onSetupResolved(ready))
    }

    fun destroy() {
        silenceWatch?.let { handler.removeCallbacks(it) }
        streamJob?.cancel()
        stt?.destroy()
        stt = null
        tts?.shutdown()
        tts = null
    }

    // --- Recognition ---

    private fun startRecognition() {
        val engine = stt ?: SttEngine(context, recognitionListener).also { stt = it }
        if (!engine.available) {
            apply(machine.onError(VoiceStateMachine.ErrorReason.RECOGNIZER_FAILED))
            return
        }
        // On-device first; when only network recognition exists and we're offline the OS errors out,
        // mapped to NO_INTERNET below.
        engine.start(speakLanguage)
    }

    private val recognitionListener = object : SttEngine.Listener {
        override fun onReady() = Unit
        override fun onPartial(text: String) {
            _ui.value = _ui.value.copy(partialTranscript = text)
            // Speech resets the silence window.
            scheduleSilenceWatch()
        }
        override fun onFinal(text: String) {
            val normalized = VoiceTextNormalizer.normalize(text)
            finalTranscript = normalized
            _ui.value = _ui.value.copy(partialTranscript = normalized)
            apply(machine.onFinalTranscript())
            machine.armThinking(System.currentTimeMillis())
            scheduleThinkingWatch()
            sendTurn(normalized)
        }
        override fun onAmplitude(rms: Float) {
            if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) {
                _ui.value = _ui.value.copy(amplitude = rms)
            }
        }
        override fun onEndOfSpeech() {
            // 1.2 s of quiet after the final result ends the turn: the recognizer stops itself;
            // results arrive in onResults shortly after.
        }
        override fun onError(code: Int) {
            when (code) {
                android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    apply(machine.onError(VoiceStateMachine.ErrorReason.MIC_DENIED))
                android.speech.SpeechRecognizer.ERROR_NETWORK,
                android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                android.speech.SpeechRecognizer.ERROR_SERVER ->
                    apply(machine.onError(VoiceStateMachine.ErrorReason.NO_INTERNET))
                android.speech.SpeechRecognizer.ERROR_NO_MATCH,
                android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (machine.snapshot.state == VoiceStateMachine.State.THINKING) {
                        apply(machine.onError(VoiceStateMachine.ErrorReason.UNKNOWN))
                    } else {
                        apply(machine.onRecognizerError(System.currentTimeMillis()))
                    }
                }
                android.speech.SpeechRecognizer.ERROR_CLIENT -> Unit // our own cancel; stay quiet
                else -> {
                    if (machine.snapshot.state == VoiceStateMachine.State.THINKING) {
                        apply(machine.onError(VoiceStateMachine.ErrorReason.UNKNOWN))
                    } else {
                        apply(machine.onRecognizerError(System.currentTimeMillis()))
                    }
                }
            }
        }
    }

    // --- Turn pipeline: stream reply, speak sentences as they complete ---

    private fun sendTurn(text: String) {
        silenceWatch?.let { handler.removeCallbacks(it) }
        streamJob?.cancel()
        // Offline tools first (spec 3.8): QR / convert / compress match on the phone.
        when (ToolKeywords.match(text)) {
            ToolKeywords.Tool.CONVERT -> {
                val parsed = UnitConverter.parse(text)
                if (parsed != null) {
                    // Spec 3.8: tool results are normal chat messages in the transcript, not only spoken.
                    streamJob = scope.launch {
                        val result = UnitConverter.format(parsed)
                        val conversation = chat.ensureConversation(activeConversationId, "Conversion: " + text.take(24), chatLanguage)
                        activeConversationId = conversation.id
                        val now = System.currentTimeMillis()
                        val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(now))
                        chat.appendLocalMessage(conversation.id, com.askpico.pico.data.Message(fromUser = true, text = text, time = time, createdAt = now, fromVoice = true))
                        chat.appendLocalMessage(
                            conversation.id,
                            com.askpico.pico.data.Message(fromUser = false, text = result, time = time, createdAt = now, toolLabel = "convert"),
                        )
                        speakLocalResult(result)
                    }
                    return
                }
            }
            ToolKeywords.Tool.QR -> {
                streamJob = scope.launch { runQrTool(text) }
                return
            }
            ToolKeywords.Tool.COMPRESS -> {
                // Compress needs the system image picker, which only the UI can open:
                // signal Home through a pending request instead of a backend call.
                pendingCompressPick = true
                streamJob = scope.launch { speakLocalResult(pickImagePrompt) }
                return
            }
            ToolKeywords.Tool.NONE -> Unit
        }
        // Native mini-features (spec 7/M30): clock actions launch directly; sensitive actions confirm first.
        NativeIntentParser.parse(text)?.let { action ->
            streamJob = scope.launch { proposeNativeAction(action, text) }
            return
        }
        streamJob = scope.launch {
            sentencer.flush()
            var speakableBuffered = StringBuilder()
            var firstSpoken = false
            var urduVoiceMissingShown = false
            chat.streamTurn(activeConversationId, text, voice = true, newChat = activeConversationId == null)
                .collect { event ->
                    when (event) {
                        is StreamEvent.TextDelta -> {
                            speakableBuffered.append(event.text)
                            val sentences = sentencer.feed(event.text)
                            sentences.forEach { sentence ->
                                val clean = SpeakableText.clean(sentence)
                                if (clean.isNotEmpty()) {
                                    val lang = SpeakableText.languageFor(clean)
                                    val id = tts?.speak(clean, lang)
                                    if (id == null && lang.startsWith("ur") && !urduVoiceMissingShown) {
                                        // Urdu voice missing: text reply only + setup card (spec 5.4).
                                        urduVoiceMissingShown = true
                                        machine.onError(VoiceStateMachine.ErrorReason.UNKNOWN)
                                        _ui.value = _ui.value.copy(state = VoiceStateMachine.State.NEEDS_SETUP)
                                    }
                                    if (!firstSpoken && id != null) {
                                        firstSpoken = true
                                        cancelThinkingWatch()
                                        apply(machine.onSpeechStart())
                                    }
                                }
                            }
                        }
                        is StreamEvent.SentenceReady -> Unit // deltas already feed the sentencer
                        is StreamEvent.Done -> {
                            event.conversationId?.let { activeConversationId = it }
                            sentencer.flush()?.let { rest ->
                                val clean = SpeakableText.clean(rest)
                                if (clean.isNotEmpty()) {
                                    val id = tts?.speak(clean, SpeakableText.languageFor(clean))
                                    if (!firstSpoken && id != null) {
                                        firstSpoken = true
                                        cancelThinkingWatch()
                                        apply(machine.onSpeechStart())
                                    }
                                }
                            }
                            if (!firstSpoken) {
                                // Nothing speakable (empty reply or missing voices): end quietly.
                                apply(machine.onInterrupt())
                            }
                        }
                        is StreamEvent.Error -> {
                            apply(machine.onError(
                                if (event.code == com.askpico.pico.data.StreamError.NETWORK) VoiceStateMachine.ErrorReason.NETWORK
                                else VoiceStateMachine.ErrorReason.UNKNOWN,
                            ))
                        }
                    }
                }
        }
    }

    /** Home observes this: true means the user asked for image compression and the picker must open. */
    var pendingCompressPick: Boolean = false

    var pickImagePrompt: String = "Open the picker and choose the photo."

    /** QR generator runs fully on-device; result lands in the transcript as an image message. */
    private suspend fun runQrTool(text: String) {
        val payload = ToolKeywords.qrPayload(text)
        val bitmap = QrTool.generate(payload)
        if (bitmap == null) {
            speakLocalResult(qrFailedPrompt)
            return
        }
        val uri = QrTool.saveToCache(context, bitmap)
        val conversation = chat.ensureConversation(activeConversationId, "QR: " + payload.take(24), chatLanguage)
        activeConversationId = conversation.id
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(now))
        chat.appendLocalMessage(conversation.id, com.askpico.pico.data.Message(fromUser = true, text = text, time = time, createdAt = now, fromVoice = true))
        chat.appendLocalMessage(
            conversation.id,
            com.askpico.pico.data.Message(
                fromUser = false,
                text = qrReadyText,
                time = time,
                createdAt = now,
                imageUri = uri?.toString(),
                toolLabel = "qr",
            ),
        )
        speakLocalResult(qrReadyText)
    }

    var qrReadyText: String = "Your QR code is ready in the chat."
    var qrFailedPrompt: String = "Sorry, I could not make that QR code."

    // --- Native mini-features: clock direct launch, sensitive actions confirm first ---

    data class PendingNativeAction(val action: NativeAction, val question: String, val originalText: String)

    /** Home observes this; non-null shows the confirm card for sensitive actions. */
    val pendingNative = kotlinx.coroutines.flow.MutableStateFlow<PendingNativeAction?>(null)

    private fun durationLabel(seconds: Int): String = when {
        seconds % 3600 == 0 -> "${seconds / 3600} hr"
        seconds % 60 == 0 -> "${seconds / 60} min"
        else -> "$seconds s"
    }

    private fun confirmQuestion(action: NativeAction): String = when (action) {
        is NativeAction.Call -> context.getString(com.askpico.pico.R.string.native_confirm_call, action.number)
        is NativeAction.Alarm -> context.getString(com.askpico.pico.R.string.native_confirm_alarm, "%d:%02d".format(action.hour, action.minute))
        is NativeAction.Timer -> context.getString(com.askpico.pico.R.string.native_confirm_timer, durationLabel(action.seconds))
        NativeAction.CancelTimer -> context.getString(com.askpico.pico.R.string.timer_stop_action)
        is NativeAction.Share -> context.getString(com.askpico.pico.R.string.native_confirm_share)
    }

    private suspend fun proposeNativeAction(action: NativeAction, originalText: String) {
        when (action) {
            is NativeAction.Timer -> startClockTimer(action, originalText)
            NativeAction.CancelTimer -> cancelClockTimer(originalText)
            is NativeAction.Alarm -> launchNativeAction(action, originalText, confirmQuestion(action))
            else -> {
                val question = confirmQuestion(action)
                pendingNative.value = PendingNativeAction(action, question, originalText)
                speakLocalResult(question)
            }
        }
    }

    private suspend fun startClockTimer(action: NativeAction.Timer, originalText: String) {
        val intent = NativeIntents.timer(context, action.seconds, "Pico")
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (launched) restorePicoAfterClockLaunch()
        val result = if (launched) {
            context.getString(com.askpico.pico.R.string.timer_started, durationLabel(action.seconds))
        } else {
            context.getString(com.askpico.pico.R.string.native_unavailable)
        }
        recordNativeTurn(originalText, result)
        speakLocalResult(result)
    }

    private suspend fun restorePicoAfterClockLaunch() {
        kotlinx.coroutines.delay(900)
        if (PicoTask.foreground) return
        PicoTask.bringToFront(context)
        repeat(6) {
            kotlinx.coroutines.delay(100)
            if (PicoTask.foreground) return
        }
        PicoTask.startToFront(context)
        kotlinx.coroutines.delay(250)
    }

    private suspend fun cancelClockTimer(originalText: String) {
        val delivered = ClockTimerController.stopCreatedTimer(context)
        val result = context.getString(
            if (delivered) com.askpico.pico.R.string.timer_stopped else com.askpico.pico.R.string.native_unavailable,
        )
        recordNativeTurn(originalText, result)
        speakLocalResult(result)
    }

    /** Confirm tapped for sensitive actions: launch, record the turn in the transcript, speak the ack. */
    fun confirmNativeAction() {
        val pending = pendingNative.value ?: return
        pendingNative.value = null
        launchNativeAction(pending.action, pending.originalText, pending.question)
    }

    private fun launchNativeAction(action: NativeAction, originalText: String, question: String) {
        streamJob?.cancel()
        streamJob = scope.launch {
            val intent = when (action) {
                is NativeAction.Call -> NativeIntents.dial(action.number)
                is NativeAction.Alarm -> NativeIntents.alarm(action.hour, action.minute, "Pico")
                is NativeAction.Timer,
                NativeAction.CancelTimer -> throw IllegalStateException("Clock timers are handled without confirmation")
                is NativeAction.Share -> NativeIntents.shareText(context, action.text)
            }
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            val resultText = context.getString(
                if (launched) com.askpico.pico.R.string.native_confirmed else com.askpico.pico.R.string.native_unavailable,
            )
            recordNativeTurn(originalText, question + " " + resultText)
            speakLocalResult(resultText)
        }
    }

    private suspend fun recordNativeTurn(originalText: String, assistantText: String) = withContext(NonCancellable) {
        val conversation = chat.ensureConversation(activeConversationId, assistantText.take(28), chatLanguage)
        activeConversationId = conversation.id
        val now = System.currentTimeMillis()
        val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(now))
        chat.appendLocalMessage(conversation.id, com.askpico.pico.data.Message(fromUser = true, text = originalText, time = time, createdAt = now, fromVoice = true))
        chat.appendLocalMessage(
            conversation.id,
            com.askpico.pico.data.Message(fromUser = false, text = assistantText, time = time, createdAt = now, toolLabel = "native"),
        )
    }

    /** Cancel tapped or a new hold started: drop the pending action quietly. */
    fun cancelNativeAction(speak: Boolean = true) {
        if (pendingNative.value == null) return
        pendingNative.value = null
        if (speak) {
            streamJob?.cancel()
            streamJob = scope.launch { speakLocalResult(context.getString(com.askpico.pico.R.string.native_cancelled)) }
        }
    }

    /** Speaks a locally computed tool result and ends the turn without the backend. */
    private suspend fun speakLocalResult(text: String) {
        val id = tts?.speak(text, SpeakableText.languageFor(text))
        if (id != null) {
            cancelThinkingWatch()
            apply(machine.onSpeechStart())
        } else {
            apply(machine.onInterrupt())
        }
    }

    /** Approximate speaking loudness: pulses with sentence progress (Visualizer-free, spec 5.7). */
    private fun onSentenceDone() {
        scope.launch {
            // TTS fires done per utterance; when the queue is empty the machine goes idle.
            if (machine.snapshot.state == VoiceStateMachine.State.SPEAKING) {
                delay(150)
                apply(machine.onSpeechEnd())
            }
        }
    }

    /** Bounded THINKING: no transcript/first speech within the timeout -> safe retry error. */
    private fun scheduleThinkingWatch() {
        thinkingWatch?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            if (machine.thinkingExpired(System.currentTimeMillis())) {
                streamJob?.cancel()
                apply(machine.onThinkingTimeout())
            }
        }
        thinkingWatch = runnable
        handler.postDelayed(runnable, 12_500L)
    }

    private fun cancelThinkingWatch() {
        thinkingWatch?.let { handler.removeCallbacks(it) }
        thinkingWatch = null
    }

    private fun scheduleSilenceWatch() {
        silenceWatch?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            if (machine.silenceExpired(System.currentTimeMillis())) {
                stt?.cancel()
                apply(machine.onSilenceTimeout())
            } else if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) {
                scheduleSilenceWatch()
            }
        }
        silenceWatch = runnable
        handler.postDelayed(runnable, 1_000L)
    }

    // --- Effect application ---

    private fun apply(effects: List<VoiceStateMachine.Effect>) {
        effects.forEach { effect ->
            when (effect) {
                VoiceStateMachine.Effect.StartRecognition -> startRecognition()
                VoiceStateMachine.Effect.StopRecognitionAndSend -> stt?.stop()
                VoiceStateMachine.Effect.CancelQuietly -> {
                    stt?.cancel()
                    streamJob?.cancel()
                }
                VoiceStateMachine.Effect.StopSpeaking -> {
                    tts?.stop()
                    streamJob?.cancel()
                }
                VoiceStateMachine.Effect.ShowSetupCard -> Unit // ui state carries NEEDS_SETUP
                is VoiceStateMachine.Effect.ShowError -> _ui.value = _ui.value.copy(error = effect.reason)
            }
        }
        val errorReason = if (machine.snapshot.state == VoiceStateMachine.State.ERROR) _ui.value.error else null
        _ui.value = _ui.value.copy(state = machine.snapshot.state, error = errorReason).let {
            if (machine.snapshot.state != VoiceStateMachine.State.LISTENING) it.copy(amplitude = 0f) else it
        }
    }
}
