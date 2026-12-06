package com.askpico.pico.voice.speech

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.askpico.pico.voice.SpeakableText
import com.askpico.pico.voice.TtsEngine
import com.askpico.pico.voice.speech.VoiceMarkup.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/**
 * Layer 11 and latency-first pipelining. Every reply runs through here:
 *
 *  tags -> normalize -> segment -> render (native TTS to a file, one at a time) ->
 *  shape (EQ, fades, volume) -> ordered playback queue (speech, pauses, breaths).
 *
 * Rendering of chunk N+1 overlaps playback of chunk N, so the first chunk starts as soon as it
 * is ready. Cancel is immediate: queued audio is dropped, the output is paused and flushed, and
 * in-flight renders are abandoned. Breath clips are inserted only before longer chunks, never
 * twice in a row, and never before the very first chunk (that would delay first audio).
 */
class SpeechPipeline(
    private val tts: () -> TtsEngine?,
    private val cacheDir: File,
    private val onDrained: () -> Unit,
) {
    private class Clip(val rate: Int, val samples: ShortArray)

    private val renderLock = Mutex()
    private val outstanding = AtomicInteger(0)
    private val random = Random.Default
    @Volatile private var firstOfTurn = true
    @Volatile private var lastBreath = -1
    private var session: CoroutineScope? = null
    private var queue: Channel<Deferred<Clip?>>? = null
    private var track: AudioTrack? = null
    private var trackRate = 0

    /** Queues one spoken sentence. Returns false when no offline voice exists for the language. */
    fun say(text: String, languageTag: String): Boolean {
        val engine = tts() ?: return false
        if (!engine.hasVoice(languageTag)) return false
        val urdu = languageTag.startsWith("ur")
        val pieces = VoiceMarkup.parse(text)
            .map { it.copy(text = SpeechNormalizer.normalize(it.text, urdu)) }
            .filter { it.text.isNotBlank() || it.before.isNotEmpty() }
        if (pieces.isEmpty()) return false
        val chunks = SpeechSegmenter.plan(pieces, firstOfTurn)
        if (chunks.isEmpty()) return false
        firstOfTurn = false
        val q = ensureSession()
        chunks.forEachIndexed { index, chunk ->
            val breathFirst = index > 0 && chunk.text.split(' ').size >= 12 && random.nextFloat() < 0.35f
            if (breathFirst) {
                outstanding.incrementAndGet()
                q.trySend(sessionScope().async(Dispatchers.IO) { Clip(OUT_RATE, AudioFx.breath(OUT_RATE, nextBreathVariant())) })
            }
            outstanding.incrementAndGet()
            q.trySend(sessionScope().async(Dispatchers.IO) { renderChunk(engine, chunk, urdu) })
        }
        return true
    }

    /** Barge-in or leave: drop everything queued and silence the output immediately. */
    fun cancel() {
        session?.coroutineContext?.get(Job)?.cancel()
        session = null
        queue?.close()
        queue = null
        outstanding.set(0)
        firstOfTurn = true
        runCatching {
            track?.pause()
            track?.flush()
        }
    }

    fun shutdown() {
        cancel()
        runCatching { track?.release() }
        track = null
    }

    private fun sessionScope(): CoroutineScope = session ?: error("session not started")

    private fun ensureSession(): Channel<Deferred<Clip?>> {
        queue?.let { if (session?.coroutineContext?.get(Job)?.isActive == true) return it }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val q = Channel<Deferred<Clip?>>(Channel.UNLIMITED)
        session = scope
        queue = q
        scope.launch(Dispatchers.IO) {
            for (pending in q) {
                val clip = pending.await()
                if (clip != null) play(clip)
                if (outstanding.decrementAndGet() == 0) {
                    firstOfTurn = true
                    onDrained()
                }
            }
        }
        return q
    }

    /** Synthesizes one chunk to a file, shapes it, and appends its trailing pause. */
    private suspend fun renderChunk(engine: TtsEngine, chunk: SpeechSegmenter.Chunk, urdu: Boolean): Clip? {
        if (chunk.text.isEmpty()) return eventClip(chunk)
        val preset = SpeechStyle.jitter(SpeechStyle.preset(chunk.style, urdu), random)
        val file = File(cacheDir, "seg-${System.nanoTime()}.wav")
        val ok = renderLock.withLock {
            val done = CompletableDeferred<Boolean>()
            val started = engine.renderToFile(
                SpeakableText.clean(chunk.text),
                if (urdu) "ur-PK" else "en-US",
                preset.rate,
                preset.pitch,
                file,
            ) { done.complete(it) }
            started && (withTimeoutOrNull(RENDER_TIMEOUT_MS) { done.await() } ?: false)
        }
        val pcm = if (ok && file.exists()) AudioFx.readWav(file.readBytes()) else null
        file.delete()
        if (pcm == null) {
            android.util.Log.w("PicoVoice", "render failed ok=$ok chars=${chunk.text.length}")
            return null
        }
        val speech = AudioFx.shapeSpeech(AudioFx.resample(pcm, OUT_RATE), preset.volume)
        val pause = AudioFx.silence(OUT_RATE, SpeechStyle.jitterPause(chunk.pauseAfterMs, random))
        return Clip(OUT_RATE, AudioFx.concat(speech, pause))
    }

    private fun eventClip(chunk: SpeechSegmenter.Chunk): Clip? =
        chunk.events.firstOrNull()?.let { event ->
            when (event) {
                Event.Breath -> Clip(OUT_RATE, AudioFx.breath(OUT_RATE, nextBreathVariant()))
                Event.Sigh -> Clip(OUT_RATE, AudioFx.breath(OUT_RATE, AudioFx.SIGH_VARIANT))
                is Event.Pause -> Clip(OUT_RATE, AudioFx.silence(OUT_RATE, event.ms))
                Event.Laugh -> null // no laugh asset yet; a synthetic laugh would sound fake
            }
        }

    private fun nextBreathVariant(): Int {
        var variant = random.nextInt(AudioFx.BREATH_VARIANTS)
        if (variant == lastBreath) variant = (variant + 1) % AudioFx.BREATH_VARIANTS
        lastBreath = variant
        return variant
    }

    private suspend fun play(clip: Clip) {
        val out = trackFor(clip.rate)
        val step = clip.rate / 50 // 20 ms slices keep barge-in stop well under 100 ms
        var pos = 0
        while (pos < clip.samples.size && currentCoroutineContext().isActive) {
            val n = minOf(step, clip.samples.size - pos)
            val written = out.write(clip.samples, pos, n, AudioTrack.WRITE_BLOCKING)
            if (written <= 0) break
            pos += written
        }
    }

    private fun trackFor(rate: Int): AudioTrack {
        track?.takeIf { trackRate == rate }?.let { return it }
        track?.release()
        val minBuffer = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val created = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(maxOf(minBuffer, rate / 2) * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
            .build()
        created.play()
        track = created
        trackRate = rate
        return created
    }

    private companion object {
        const val RENDER_TIMEOUT_MS = 8_000L
        const val OUT_RATE = 24_000
    }
}
