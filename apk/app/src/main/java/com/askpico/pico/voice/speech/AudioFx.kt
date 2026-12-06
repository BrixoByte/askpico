package com.askpico.pico.voice.speech

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Layer 7 — processing on synthesized audio: WAV decode, a gentle EQ, peak normalization,
 * volume per style, and short fades so no clip clicks. Layer 9 — procedural breath and sigh
 * clips (filtered noise with an envelope). They are placeholders until licensed or recorded
 * clips are added; the doc's licensing rule forbids random internet clips.
 */
object AudioFx {
    class Pcm(val rate: Int, val samples: ShortArray)

    /** Parses a 16-bit PCM RIFF/WAVE file; a stereo file keeps its first channel. */
    fun readWav(bytes: ByteArray): Pcm? {
        if (bytes.size < 44 || String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var rate = 0
        var channels = 1
        var bits = 16
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val size = buf.getInt(pos + 4)
            val body = pos + 8
            when (id) {
                "fmt " -> {
                    channels = buf.getShort(body + 2).toInt()
                    rate = buf.getInt(body + 4)
                    bits = buf.getShort(body + 14).toInt()
                }
                "data" -> {
                    if (bits != 16 || rate <= 0 || channels <= 0) return null
                    val frameBytes = 2 * channels
                    val frames = minOf(size, bytes.size - body) / frameBytes
                    val out = ShortArray(frames) { i -> buf.getShort(body + i * frameBytes) }
                    return Pcm(rate, out)
                }
            }
            pos = body + size + (size and 1)
        }
        return null
    }

    /** Biquad filter (RBJ cookbook). */
    private class Biquad(private val b0: Double, private val b1: Double, private val b2: Double, private val a1: Double, private val a2: Double) {
        private var x1 = 0.0; private var x2 = 0.0; private var y1 = 0.0; private var y2 = 0.0
        fun run(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }

        companion object {
            fun peaking(rate: Int, freq: Double, gainDb: Double, q: Double): Biquad {
                val a = 10.0.pow(gainDb / 40)
                val w = 2 * PI * freq / rate
                val alpha = sin(w) / (2 * q)
                val cosw = cos(w)
                val a0 = 1 + alpha / a
                return Biquad((1 + alpha * a) / a0, -2 * cosw / a0, (1 - alpha * a) / a0, -2 * cosw / a0, (1 - alpha / a) / a0)
            }

            fun bandpass(rate: Int, freq: Double, q: Double): Biquad {
                val w = 2 * PI * freq / rate
                val alpha = sin(w) / (2 * q)
                val a0 = 1 + alpha
                return Biquad(alpha / a0, 0.0, -alpha / a0, -2 * cos(w) / a0, (1 - alpha) / a0)
            }
        }
    }

    /** Layer 7 EQ: cut muddiness around 250 Hz, lift clarity around 3 kHz. */
    private fun eq(rate: Int, data: DoubleArray) {
        val cut = Biquad.peaking(rate, 250.0, -2.0, 1.0)
        val lift = Biquad.peaking(rate, 3000.0, 2.0, 1.0)
        for (i in data.indices) data[i] = lift.run(cut.run(data[i]))
    }

    /**
     * Final shaping for one speech clip: EQ, peak-normalize to a consistent loudness, apply the
     * style volume, and fade the edges. Returns a new buffer at the same rate.
     */
    fun shapeSpeech(pcm: Pcm, volume: Float): ShortArray {
        val data = DoubleArray(pcm.samples.size) { pcm.samples[it] / 32768.0 }
        eq(pcm.rate, data)
        val peak = data.maxOfOrNull { kotlin.math.abs(it) } ?: 0.0
        val gain = if (peak > 0.0001) 0.7 / peak * volume else 0.0
        fade(data, pcm.rate, gain)
        return toPcm16(data)
    }

    private fun fade(data: DoubleArray, rate: Int, gain: Double) {
        val n = (rate * 0.008).toInt().coerceAtLeast(1)
        for (i in data.indices) {
            var env = 1.0
            if (i < n) env = i.toDouble() / n
            if (i >= data.size - n) env = minOf(env, (data.size - 1 - i).toDouble() / n)
            data[i] = data[i] * gain * env
        }
    }

    /** Linear resampling so every clip plays at one output rate and the audio track never restarts. */
    fun resample(pcm: Pcm, target: Int): Pcm {
        if (pcm.rate == target) return pcm
        val outSize = (pcm.samples.size.toLong() * target / pcm.rate).toInt()
        val out = ShortArray(outSize) { i ->
            val src = i.toDouble() * pcm.rate / target
            val idx = src.toInt().coerceAtMost(pcm.samples.size - 1)
            val next = (idx + 1).coerceAtMost(pcm.samples.size - 1)
            val frac = src - idx
            (pcm.samples[idx] * (1 - frac) + pcm.samples[next] * frac).toInt().toShort()
        }
        return Pcm(target, out)
    }

    fun silence(rate: Int, ms: Int): ShortArray = ShortArray((rate * ms / 1000).coerceAtLeast(0))

    /**
     * Procedural breath (variant 0-2) or sigh (variant 3). Band-passed noise with an inhale-shaped
     * envelope at about -22 dB. Deterministic per variant so the same clip sounds the same.
     */
    fun breath(rate: Int, variant: Int): ShortArray {
        val sigh = variant == SIGH_VARIANT
        val seconds = if (sigh) 1.3 else 0.9
        val center = when (variant) { 0 -> 900.0; 1 -> 1300.0; 2 -> 1700.0; else -> 600.0 }
        val n = (rate * seconds).toInt()
        val random = Random(1000 + variant)
        val filter = Biquad.bandpass(rate, center, 0.8)
        val data = DoubleArray(n) { i ->
            val t = i.toDouble() / n
            val attack = (t / 0.25).coerceAtMost(1.0)
            val release = exp(-((t - 0.4).coerceAtLeast(0.0)) * 4.0)
            filter.run(random.nextDouble(-1.0, 1.0)) * attack * release * 0.08
        }
        fade(data, rate, 1.0)
        return toPcm16(data)
    }

    const val SIGH_VARIANT = 3
    const val BREATH_VARIANTS = 3

    private fun toPcm16(data: DoubleArray): ShortArray = ShortArray(data.size) { i ->
        (data[i].coerceIn(-1.0, 1.0) * 32767).toInt().toShort()
    }

    fun concat(vararg parts: ShortArray): ShortArray {
        val out = ShortArray(parts.sumOf { it.size })
        var pos = 0
        for (p in parts) {
            p.copyInto(out, pos)
            pos += p.size
        }
        return out
    }
}
