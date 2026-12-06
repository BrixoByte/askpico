package com.askpico.pico.ui.voice

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.askpico.pico.ui.designsystem.PicoColors
import com.askpico.pico.voice.VoiceStateMachine
import kotlin.math.min

/**
 * Glow ring drawn around the static mascot (spec 5.7):
 * - idle: nothing behind the mascot, no spark lines,
 * - Listening: ring radius follows mic amplitude,
 * - Thinking: soft slow fade,
 * - Speaking: pulse tied to sentence progress (Visualizer-free approximation),
 * - Error: amber ring,
 * - reduced motion: static ring, colour only.
 */
@Composable
fun MascotGlow(
    state: VoiceStateMachine.State,
    amplitude: Float,
    speakingPulse: Boolean,
    modifier: Modifier = Modifier,
    ringWidth: Dp = Dp.Unspecified,
) {
    if (state == VoiceStateMachine.State.IDLE || state == VoiceStateMachine.State.READY) return

    val accent = PicoColors.current.Primary
    val amber = Color(0xFFF5A623)

    val infinite = rememberInfiniteTransition(label = "glow")
    val slowFade by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(animation = tween(1400), repeatMode = RepeatMode.Reverse),
        label = "slowFade",
    )
    val speakPulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(animation = tween(650), repeatMode = RepeatMode.Reverse),
        label = "speakPulse",
    )

    val color = when (state) {
        VoiceStateMachine.State.ERROR -> amber
        else -> accent
    }
    val alpha = when (state) {
        VoiceStateMachine.State.LISTENING -> 0.55f + (amplitude.coerceIn(-2f, 10f) + 2f) / 12f * 0.45f
        VoiceStateMachine.State.THINKING -> slowFade
        VoiceStateMachine.State.SPEAKING -> if (speakingPulse) speakPulse else 0.5f
        VoiceStateMachine.State.NEEDS_SETUP -> 0.4f
        VoiceStateMachine.State.ERROR -> 0.8f
        else -> 0f
    }
    val radiusScale = when (state) {
        VoiceStateMachine.State.LISTENING -> 0.62f + (amplitude.coerceIn(-2f, 10f) + 2f) / 12f * 0.12f
        else -> 0.64f
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = min(size.width, size.height) * radiusScale / 1.28f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = alpha * 0.35f), Color.Transparent),
                    center = center,
                    radius = radius * 1.5f,
                ),
                radius = radius * 1.5f,
                center = center,
            )
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = center,
                style = Stroke(width = if (ringWidth == Dp.Unspecified) 6f else ringWidth.toPx()),
            )
        }
    }
}
