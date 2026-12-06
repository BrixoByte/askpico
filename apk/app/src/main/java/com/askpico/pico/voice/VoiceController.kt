package com.askpico.pico.voice

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.ChatRepository
import com.askpico.pico.data.StreamEvent
import com.askpico.pico.tools.TimeDateTool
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

    /** Push-to-talk accumulation: recognition segments finalized mid-hold join here;
     *  the turn is sent only when the thumb releases (or real silence ends the hold). */
    private val transcript = StringBuilder()

    /** The recognizer's start/stop beeps have no official off switch. Where they play is
     *  device-specific: most recognizers use the music stream, but this device's speech
     *  service emits them as USAGE_NOTIFICATION_EVENT, which lands on the notification
     *  stream. Listening never overlaps TTS (push-to-talk), so both streams stay silent
     *  for the hold and the user's volumes are restored after. */
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var volumeBeforeHold: Map<Int, Int>? = null

    /** Consecutive recognizer network failures in one hold; a successful segment resets it. */
    private var networkErrorsInARow = 0
    private var sessionStartedAtMs = 0L
    private var backoffRestart: Runnable? = null

    /** Absolute start of the current hold: caps the total turn length regardless of speech. */
    private var holdStartedAtMs = 0L

    private companion object {
        const val MAX_HOLD_MS = 60_000L
    }

    private fun muteRecognitionBeeps() {
        if (volumeBeforeHold != null) return
        val saved = mutableMapOf<Int, Int>()
        intArrayOf(AudioManager.STREAM_MUSIC, AudioManager.STREAM_NOTIFICATION).forEach { stream ->
            saved[stream] = audio.getStreamVolume(stream)
            runCatching { audio.setStreamVolume(stream, 0, 0) }
        }
        volumeBeforeHold = saved
    }

    private fun restoreVolume() {
        val saved = volumeBeforeHold ?: return
        volumeBeforeHold = null
        saved.forEach { (stream, volume) ->
            runCatching { audio.setStreamVolume(stream, volume, 0) }
        }
    }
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
        transcript.setLength(0)
        networkErrorsInARow = 0
        holdStartedAtMs = System.currentTimeMillis()
        // Mute before recognition starts: the start beep plays the moment listening opens,
        // so silencing afterwards is already too late.
        if (effects.contains(VoiceStateMachine.Effect.StartRecognition)) muteRecognitionBeeps()
        apply(effects)
        if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) {
            if (injectionSupported()) stt?.beginInjectionCapture()
            scheduleSilenceWatch()
        }
    }

    fun onRelease() {
        cancelBackoffRestart()
        silenceWatch?.let { handler.removeCallbacks(it) }
        val effects = machine.onRelease()
        machine.armThinking(System.currentTimeMillis())
        apply(effects)
        scheduleThinkingWatch()
    }

    /** Tap the mascot while speaking: interrupt within one transition (spec 5.2). */
    fun onInterrupt() {
        cancelThinkingWatch()
        restoreVolume()
        apply(machine.onInterrupt())
    }

    fun onAppBackground() {
        cancelBackoffRestart()
        silenceWatch?.let { handler.removeCallbacks(it) }
        streamJob?.cancel()
        stt?.cancel()
        stt?.endInjectionCapture()
        restoreVolume()
        apply(machine.onAppBackground())
    }

    fun onSetupResolved(ready: Boolean) {
        apply(machine.onSetupResolved(ready))
    }

    fun destroy() {
        cancelBackoffRestart()
        silenceWatch?.let { handler.removeCallbacks(it) }
        streamJob?.cancel()
        stt?.endInjectionCapture()
        stt?.destroy()
        stt = null
        restoreVolume()
        tts?.shutdown()
        tts = null
    }

    // --- Recognition ---

    /** True only after the device probe proved the recognizer honors EXTRA_AUDIO_SOURCE. */
    private fun injectionSupported(): Boolean =
        InjectionSelfTest(context).cachedResult() == InjectionSelfTest.Result.WORKS

    private fun startRecognition() {
        val engine = stt ?: SttEngine(context, recognitionListener).also { stt = it }
        engine.injectionEnabled = injectionSupported()
        if (!engine.available) {
            apply(machine.onError(VoiceStateMachine.ErrorReason.RECOGNIZER_FAILED))
            return
        }
        // Offline-first only for Urdu (network Urdu returns empty hypotheses on this device).
        // English uses network recognition: the offline recognizer ignores the silence-length
        // extras and endpoint-cuts every short pause, while the network path honors them,
        // which means far fewer mid-hold segment restarts and fewer clipped words.
        sessionStartedAtMs = System.currentTimeMillis()
        engine.start(speakLanguage, preferOfflineRequested = speakLanguage.startsWith("ur"))
    }

    /**
     * Google's network recognizer throttles rapid successive sessions: a session that dies
     * within ~1.5 s of starting was rejected by the service, not by real silence or a real
     * network failure. Restarting instantly then storms the service and makes throttling
     * worse, so fast deaths restart after a short backoff instead.
     */
    private fun restartRecognition() {
        if (machine.snapshot.state != VoiceStateMachine.State.LISTENING) return
        val fastDeath = System.currentTimeMillis() - sessionStartedAtMs < 1500
        if (!fastDeath) {
            startRecognition()
            return
        }
        backoffRestart?.let { handler.removeCallbacks(it) }
        val runnable = Runnable {
            if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) startRecognition()
        }
        backoffRestart = runnable
        handler.postDelayed(runnable, 700)
    }

    private fun cancelBackoffRestart() {
        backoffRestart?.let { handler.removeCallbacks(it) }
        backoffRestart = null
    }

    /** True when the dying session was real listening, not an instant service rejection. */
    private fun sessionWasReal(): Boolean = System.currentTimeMillis() - sessionStartedAtMs >= 1500

    private fun appendTranscript(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (transcript.isNotEmpty()) transcript.append(' ')
        transcript.append(trimmed)
    }

    private val recognitionListener = object : SttEngine.Listener {
        override fun onReady() = Unit
        override fun onPartial(text: String) {
            networkErrorsInARow = 0
            machine.onSpeechActivity(System.currentTimeMillis())
            val prefix = transcript.toString()
            _ui.value = _ui.value.copy(partialTranscript = if (prefix.isEmpty()) text else "$prefix $text")
            scheduleSilenceWatch()
        }
        override fun onFinal(text: String) {
            networkErrorsInARow = 0
            val normalized = VoiceTextNormalizer.normalize(text)
            appendTranscript(normalized)
            val full = transcript.toString()
            _ui.value = _ui.value.copy(partialTranscript = full)
            if (machine.snapshot.state == VoiceStateMachine.State.LISTENING) {
                // Push-to-talk: a pause finalized this segment but the thumb is still down —
                // keep listening instead of ending the turn. Release alone ends it.
                startRecognition()
                return
            }
            if (machine.snapshot.state != VoiceStateMachine.State.THINKING) return
            finalTranscript = full
            machine.armThinking(System.currentTimeMillis())
            scheduleThinkingWatch()
            sendTurn(full)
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
                android.speech.SpeechRecognizer.ERROR_SERVER -> {
                    when (machine.snapshot.state) {
                        VoiceStateMachine.State.LISTENING -> {
                            // Network recognition flaps even on healthy internet. An instant
                            // death is service throttling, not connectivity: back off and retry
                            // without counting it. Only failures of real listening sessions count.
                            if (!sessionWasReal()) {
                                restartRecognition()
                            } else {
                                networkErrorsInARow += 1
                                if (networkErrorsInARow < 3) {
                                    startRecognition()
                                } else {
                                    apply(machine.onError(VoiceStateMachine.ErrorReason.NO_INTERNET))
                                }
                            }
                        }
                        VoiceStateMachine.State.THINKING -> {
                            val full = transcript.toString()
                            if (full.isNotBlank()) {
                                machine.armThinking(System.currentTimeMillis())
                                scheduleThinkingWatch()
                                sendTurn(full)
                            } else {
                                apply(machine.onError(VoiceStateMachine.ErrorReason.NO_INTERNET))
                            }
                        }
                        else -> Unit
                    }
                }
                android.speech.SpeechRecognizer.ERROR_NO_MATCH,
                android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    when (machine.snapshot.state) {
                        VoiceStateMachine.State.THINKING -> {
                            // Released but the last segment had no speech: send whatever
                            // accumulated earlier instead of failing the turn.
                            val full = transcript.toString()
                            if (full.isNotBlank()) {
                                machine.armThinking(System.currentTimeMillis())
                                scheduleThinkingWatch()
                                sendTurn(full)
                            } else {
                                apply(machine.onError(VoiceStateMachine.ErrorReason.UNKNOWN))
                            }
                        }
                        VoiceStateMachine.State.LISTENING -> {
                            // Continuous push-to-talk: a quiet segment while the user pauses is
                            // normal, not a failure. Keep listening; the silence watch bounds it.
                            restartRecognition()
                        }
                        else -> Unit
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

    /** Records a tool-answered turn in the transcript and speaks it — no backend involved. */
    private fun answerLocally(userText: String, result: String, label: String) {
        streamJob = scope.launch {
            val conversation = chat.ensureConversation(activeConversationId, result.take(24), chatLanguage)
            activeConversationId = conversation.id
            val now = System.currentTimeMillis()
            val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(now))
            chat.appendLocalMessage(conversation.id, com.askpico.pico.data.Message(fromUser = true, text = userText, time = time, createdAt = now, fromVoice = true))
            chat.appendLocalMessage(
                conversation.id,
                com.askpico.pico.data.Message(fromUser = false, text = result, time = time, createdAt = now, toolLabel = label),
            )
            speakLocalResult(result)
        }
    }

    // --- Turn pipeline: stream reply, speak sentences as they complete ---

    private fun sendTurn(text: String) {
        silenceWatch?.let { handler.removeCallbacks(it) }
        // Results are in: no more beeps can play, and TTS needs the volume back shortly.
        restoreVolume()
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
        // Language enforcement (owner request): the selected voice language is the only reply
        // language. The other supported language gets a switch instruction in the selected
        // language; anything Pico cannot speak gets a polite refusal. Both answers are local,
        // so they are instant, free, and always in the right language themselves.
        val urduSelected = speakLanguage.startsWith("ur")
        when (com.askpico.pico.tools.LanguageGuard.check(text, urduSelected)) {
            com.askpico.pico.tools.LanguageGuard.Verdict.OTHER_SUPPORTED -> {
                android.util.Log.i("PicoLang", "other supported language detected")
                answerLocally(text, com.askpico.pico.tools.LanguageGuard.switchInstruction(urduSelected), "language")
                return
            }
            com.askpico.pico.tools.LanguageGuard.Verdict.UNSUPPORTED -> {
                android.util.Log.i("PicoLang", "unsupported language detected")
                answerLocally(text, com.askpico.pico.tools.LanguageGuard.unsupportedMessage(urduSelected), "language")
                return
            }
            com.askpico.pico.tools.LanguageGuard.Verdict.MATCH -> Unit
        }
        // Clock questions (what time / day / date) never reach the model: the phone answers
        // from its own clock, exactly as specific as the question.
        val clockParts = TimeDateTool.match(text)
        if (clockParts == null && TimeDateTool.hasClockToken(text)) {
            // Near miss: a clock word was present but other content blocked the local answer.
            // Logging the residue (never the full transcript) shows exactly which spelling
            // variant or extra word needs handling, without exposing what the user said.
            android.util.Log.i("PicoClock", "clock near-miss residue=" + TimeDateTool.residue(text).joinToString("|"))
        }
        clockParts?.let { parts ->
            android.util.Log.i("PicoClock", "clock intercept parts=$parts")
            streamJob = scope.launch {
                val urdu = speakLanguage.startsWith("ur")
                val result = TimeDateTool.answer(parts, urdu = urdu)
                val conversation = chat.ensureConversation(activeConversationId, "Clock: " + text.take(24), chatLanguage)
                activeConversationId = conversation.id
                val now = System.currentTimeMillis()
                val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(now))
                chat.appendLocalMessage(conversation.id, com.askpico.pico.data.Message(fromUser = true, text = text, time = time, createdAt = now, fromVoice = true))
                chat.appendLocalMessage(
                    conversation.id,
                    com.askpico.pico.data.Message(fromUser = false, text = result, time = time, createdAt = now, toolLabel = "clock"),
                )
                speakLocalResult(result)
            }
            return
        }
        // Native mini-features (spec 7/M30): clock actions launch directly; sensitive actions confirm first.
        NativeIntentParser.parse(text)?.let { action ->
            streamJob = scope.launch { proposeNativeAction(action, text) }
            return
        }
        streamJob = scope.launch {
            // English-brain pipeline (owner decision): Urdu input is translated to English so
            // the model reasons in its strongest language; replies are translated back for
            // speech. Translation failure never blocks the turn — original text is used.
            val urduMode = speakLanguage.startsWith("ur")
            val text = if (urduMode) {
                com.askpico.pico.voice.PicoTranslator.toEnglish(text) ?: text
            } else {
                text
            }
            val turnStartMs = System.currentTimeMillis()
            android.util.Log.i("PicoLatency", "turn start")
            sentencer.flush()
            var speakableBuffered = StringBuilder()
            var firstSpoken = false
            var urduVoiceMissingShown = false
            chat.streamTurn(activeConversationId, text, voice = true, newChat = activeConversationId == null, voiceLanguage = speakLanguage)
                .collect { event ->
                    when (event) {
                        is StreamEvent.TextDelta -> {
                            speakableBuffered.append(event.text)
                            val sentences = sentencer.feed(event.text)
                            sentences.forEach { sentence ->
                                val clean0 = SpeakableText.clean(sentence)
                                val clean = if (urduMode && clean0.isNotEmpty()) {
                                    com.askpico.pico.voice.PicoTranslator.toUrdu(clean0) ?: clean0
                                } else {
                                    clean0
                                }
                                if (clean.isNotEmpty()) {
                                    val lang = if (urduMode) "ur" else SpeakableText.languageFor(clean)
                                    if (!firstSpoken) android.util.Log.i("PicoLatency", "first reply speech after ms=" + (System.currentTimeMillis() - turnStartMs))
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
        is NativeAction.Timer -> context.getString(com.askpico.pico.R.string.native_confirm_timer, durationLabel(action.seconds))
        NativeAction.CancelTimer -> context.getString(com.askpico.pico.R.string.timer_stop_action)
        is NativeAction.Alarm,
        is NativeAction.CancelAlarm,
        NativeAction.ListAlarms -> ""
        is NativeAction.Share -> context.getString(com.askpico.pico.R.string.native_confirm_share)
    }

    private suspend fun streamJob2launchAlarm(action: NativeAction.Alarm, originalText: String) {
        com.askpico.pico.alarm.PicoAlarms.ensureChannel(context)
        com.askpico.pico.alarm.PicoAlarms.schedule(context, action.hour, action.minute, "Pico")
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, action.hour)
            set(java.util.Calendar.MINUTE, action.minute)
        }
        val label = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(cal.time)
        val urdu = speakLanguage.startsWith("ur")
        val text = if (urdu) "Alarm $label par lag gaya." else "Alarm set for $label."
        recordNativeTurn(originalText, text)
        speakLocalResult(text)
    }

    private suspend fun streamJob2cancelAlarm(action: NativeAction.CancelAlarm, originalText: String) {
        val urdu = speakLanguage.startsWith("ur")
        val n = com.askpico.pico.alarm.PicoAlarms.cancel(context, action.hour, action.minute)
        val text = when {
            n > 0 -> if (urdu) "Alarm band kar diya." else "Alarm turned off."
            com.askpico.pico.alarm.PicoAlarms.list(context).isEmpty() ->
                if (urdu) "Koi alarm set nahi hai." else "There are no alarms set."
            else -> if (urdu) "Is time ka koi alarm nahi mila." else "No alarm matches that time."
        }
        recordNativeTurn(originalText, text)
        speakLocalResult(text)
    }

    private suspend fun streamJob2listAlarms(originalText: String) {
        val urdu = speakLanguage.startsWith("ur")
        val alarms = com.askpico.pico.alarm.PicoAlarms.list(context)
        val text = if (alarms.isEmpty()) {
            if (urdu) "Koi alarm set nahi hai." else "There are no alarms set."
        } else {
            val fmt = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US)
            val items = alarms.joinToString(if (urdu) ", " else ", ") { e ->
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.HOUR_OF_DAY, e.hour)
                    set(java.util.Calendar.MINUTE, e.minute)
                }
                fmt.format(cal.time)
            }
            if (urdu) "Aapke alarms: $items" else "Your alarms: $items"
        }
        recordNativeTurn(originalText, text)
        speakLocalResult(text)
    }

    private suspend fun proposeNativeAction(action: NativeAction, originalText: String) {
        when (action) {
            is NativeAction.Alarm -> streamJob2launchAlarm(action, originalText)
            is NativeAction.CancelAlarm -> streamJob2cancelAlarm(action, originalText)
            is NativeAction.ListAlarms -> streamJob2listAlarms(originalText)
            is NativeAction.Alarm,
            is NativeAction.CancelAlarm,
            NativeAction.ListAlarms -> Unit // handled before the confirm dispatch
            is NativeAction.Timer -> startClockTimer(action, originalText)
            NativeAction.CancelTimer -> cancelClockTimer(originalText)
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
                is NativeAction.Timer,
                NativeAction.CancelTimer -> throw IllegalStateException("Clock timers are handled without confirmation")
                is NativeAction.Share -> NativeIntents.shareText(context, action.text)
                is NativeAction.Alarm,
                is NativeAction.CancelAlarm,
                NativeAction.ListAlarms -> throw IllegalStateException("Alarms are handled before launch")
            }
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            // Confirmations speak the outcome after it happened, in the selected voice language —
            // never a midway "opening now", and never English inside an Urdu session.
            val urdu = speakLanguage.startsWith("ur")
            val resultText = when {
                launched -> context.getString(com.askpico.pico.R.string.native_confirmed)
                else -> context.getString(com.askpico.pico.R.string.native_unavailable)
            }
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
            val now = System.currentTimeMillis()
            // One turn is at most 60 s of holding, however continuous the speech is:
            // longer holds are almost always a pocket press or a forgotten thumb.
            if (now - holdStartedAtMs >= MAX_HOLD_MS && machine.snapshot.state == VoiceStateMachine.State.LISTENING) {
                onRelease()
            } else if (machine.silenceExpired(now)) {
                if (transcript.isNotBlank()) {
                    // The user said something and then went quiet: end the turn like a release
                    // rather than dropping their words.
                    onRelease()
                } else {
                    stt?.cancel()
        stt?.endInjectionCapture()
                    apply(machine.onSilenceTimeout())
                }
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
                VoiceStateMachine.Effect.StopRecognitionAndSend -> {
                    val moreComing = stt?.stop() == true
                    if (!moreComing) {
                        // Released while the recognizer was between segments: nothing further
                        // will arrive, so the accumulated transcript is the whole turn. Sending
                        // it here is the difference between a slightly shorter transcript and
                        // the turn hanging until the thinking timeout with no reply at all.
                        handler.post {
                            val full = transcript.toString()
                            if (full.isNotBlank()) {
                                scheduleThinkingWatch()
                                sendTurn(full)
                            } else {
                                apply(machine.onInterrupt())
                            }
                        }
                    }
                }
                VoiceStateMachine.Effect.CancelQuietly -> {
                    stt?.cancel()
        stt?.endInjectionCapture()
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
        // Only LISTENING and THINKING can still produce recognizer beeps (results in flight);
        // every other state means recognition is over and the user's volume comes back.
        if (machine.snapshot.state != VoiceStateMachine.State.LISTENING &&
            machine.snapshot.state != VoiceStateMachine.State.THINKING
        ) {
            restoreVolume()
        }
        val errorReason = if (machine.snapshot.state == VoiceStateMachine.State.ERROR) _ui.value.error else null
        _ui.value = _ui.value.copy(state = machine.snapshot.state, error = errorReason).let {
            if (machine.snapshot.state != VoiceStateMachine.State.LISTENING) it.copy(amplitude = 0f) else it
        }
    }
}
