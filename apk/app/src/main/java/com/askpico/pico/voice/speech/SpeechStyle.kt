package com.askpico.pico.voice.speech

import com.askpico.pico.voice.speech.VoiceMarkup.Style
import kotlin.random.Random

/**
 * Layers 5, 6 and 10 — emotion presets, pause timings and humanization jitter.
 * English and Urdu keep separate preset tables on purpose (doc: rhythm differs per language).
 * Starting values come from the plan and must be tuned by listening tests.
 */
object SpeechStyle {
    const val PAUSE_COMMA_MS = 150
    const val PAUSE_FULL_STOP_MS = 350
    const val PAUSE_QUESTION_MS = 400
    const val PAUSE_PARAGRAPH_MS = 600

    data class Preset(val rate: Float, val pitch: Float, val volume: Float)

    private val english = mapOf(
        Style.NORMAL to Preset(0.95f, 1.00f, 1.00f),
        Style.WHISPER to Preset(0.85f, 1.03f, 0.60f),
        Style.EXCITED to Preset(1.08f, 1.06f, 1.10f),
        Style.SAD to Preset(0.88f, 0.94f, 0.85f),
        Style.SERIOUS to Preset(0.94f, 0.98f, 1.00f),
        Style.SOFT to Preset(0.92f, 1.01f, 0.80f),
    )

    private val urdu = mapOf(
        Style.NORMAL to Preset(0.95f, 1.00f, 1.00f),
        Style.WHISPER to Preset(0.85f, 1.03f, 0.60f),
        Style.EXCITED to Preset(1.08f, 1.06f, 1.10f),
        Style.SAD to Preset(0.88f, 0.94f, 0.85f),
        Style.SERIOUS to Preset(0.94f, 0.98f, 1.00f),
        Style.SOFT to Preset(0.92f, 1.01f, 0.80f),
    )

    fun preset(style: Style, isUrdu: Boolean): Preset = (if (isUrdu) urdu else english).getValue(style)

    /** Layer 10 — small per-chunk variation so speech is not perfectly uniform. Numbers stay intact. */
    fun jitter(preset: Preset, random: Random = Random.Default): Preset = Preset(
        rate = (preset.rate * (1f + around(random, 0.03f))).coerceIn(0.5f, 1.5f),
        pitch = (preset.pitch * (1f + around(random, 0.03f))).coerceIn(0.5f, 1.5f),
        volume = (preset.volume * (1f + around(random, 0.03f))).coerceIn(0.1f, 1f),
    )

    private fun around(random: Random, span: Float): Float = (random.nextFloat() * 2f - 1f) * span

    /** Layer 6 — pause length varies by about ±10 %, never uniform. */
    fun jitterPause(ms: Int, random: Random = Random.Default): Int =
        if (ms <= 0) 0 else (ms * (1f + around(random, 0.1f))).toInt()
}
