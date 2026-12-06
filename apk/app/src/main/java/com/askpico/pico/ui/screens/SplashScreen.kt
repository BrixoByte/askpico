package com.askpico.pico.ui.screens

import android.app.Activity
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.askpico.pico.R
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.theme.AppFonts
import com.askpico.pico.ui.theme.PicoTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object SplashTokens {
    val Background = Color(0xFF050705)
    val FrostColor = Color(0xFF050705)
    const val FrostCenterAlpha = 0.38f
    const val FrostMidAlpha = 0.18f
    const val FrostSizeScale = 1.6f
    const val FrostStartMillis = 150L
    const val FrostInMillis = 300
    const val BlurredBackgroundScale = 1.08f
    val BackgroundBlur = 10.dp
    const val MinimumDisplayMillis = 1400L
    const val ReducedMotionMillis = 600L
    const val ExitMillis = 250
    const val GlowInMillis = 500
    const val MascotStartMillis = 100L
    const val TextStartMillis = 400L
    const val TextInMillis = 450
    const val IdleMillis = 1800
    const val MaxWidth = 600
    const val MascotWidthFraction = 0.45f
    const val MascotCenterYFraction = 0.30f
    val MascotMax = 240.dp
    val TextGap = 20.dp
}

private val SineInOut = Easing { fraction -> ((1f - cos(fraction * PI.toFloat())) / 2f) }

class SplashState(
    initialGlow: Float = 0f,
    initialScale: Float = 0.85f,
    initialMascotAlpha: Float = 0f,
    initialTextAlpha: Float = 0f,
    initialTextOffset: Float = 12f,
    initialFrostAlpha: Float = 0f,
) {
    val glowAlpha = Animatable(initialGlow)
    val frostAlpha = Animatable(initialFrostAlpha)
    val mascotScale = Animatable(initialScale)
    val mascotAlpha = Animatable(initialMascotAlpha)
    val textAlpha = Animatable(initialTextAlpha)
    val textOffset = Animatable(initialTextOffset)
    val exitAlpha = Animatable(1f)

    suspend fun enter(reducedMotion: Boolean) {
        if (reducedMotion) {
            glowAlpha.snapTo(1f)
            frostAlpha.snapTo(1f)
            mascotScale.snapTo(1f)
            mascotAlpha.snapTo(1f)
            textAlpha.snapTo(1f)
            textOffset.snapTo(0f)
            return
        }
        kotlinx.coroutines.coroutineScope {
            launch {
                glowAlpha.animateTo(1f, tween(SplashTokens.GlowInMillis, easing = FastOutSlowInEasing))
            }
            launch {
                delay(SplashTokens.FrostStartMillis)
                frostAlpha.animateTo(1f, tween(SplashTokens.FrostInMillis, easing = FastOutSlowInEasing))
            }
            launch {
                delay(SplashTokens.MascotStartMillis)
                mascotAlpha.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
            }
            launch {
                delay(SplashTokens.MascotStartMillis)
                mascotScale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 180f))
            }
            launch {
                delay(SplashTokens.TextStartMillis)
                textAlpha.animateTo(1f, tween(SplashTokens.TextInMillis, easing = FastOutSlowInEasing))
            }
            launch {
                delay(SplashTokens.TextStartMillis)
                textOffset.animateTo(0f, tween(SplashTokens.TextInMillis, easing = FastOutSlowInEasing))
            }
        }
    }

    suspend fun exit(reducedMotion: Boolean) {
        if (!reducedMotion) exitAlpha.animateTo(0f, tween(SplashTokens.ExitMillis))
    }

    companion object {
        fun finalState() = SplashState(
            initialGlow = 1f,
            initialScale = 1f,
            initialMascotAlpha = 1f,
            initialTextAlpha = 1f,
            initialTextOffset = 0f,
            initialFrostAlpha = 1f,
        )
    }
}

@Composable
fun SplashScreen(startDestination: String?, onFinished: (String) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val state = remember { SplashState() }
    val startedAt = remember { SystemClock.elapsedRealtime() }

    DisposableEffect(view) {
        val activity = view.context as? Activity
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        val previousBehavior = controller?.systemBarsBehavior
        val previousCutoutMode = window?.attributes?.layoutInDisplayCutoutMode
        if (window != null && controller != null) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val attributes = window.attributes
                attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = attributes
            }
        }
        onDispose {
            if (window != null && controller != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
                controller.show(WindowInsetsCompat.Type.systemBars())
                previousBehavior?.let { controller.systemBarsBehavior = it }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && previousCutoutMode != null) {
                    val attributes = window.attributes
                    attributes.layoutInDisplayCutoutMode = previousCutoutMode
                    window.attributes = attributes
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        state.enter(reducedMotion)
    }
    LaunchedEffect(startDestination) {
        val destination = startDestination ?: return@LaunchedEffect
        val minimum = if (reducedMotion) SplashTokens.ReducedMotionMillis else SplashTokens.MinimumDisplayMillis
        val remaining = minimum - (SystemClock.elapsedRealtime() - startedAt)
        if (remaining > 0) delay(remaining)
        state.exit(reducedMotion)
        onFinished(destination)
    }

    SplashContent(state = state, reducedMotion = reducedMotion)
}

@Composable
private fun SplashContent(state: SplashState, reducedMotion: Boolean) {
    val density = LocalDensity.current
    val infinite = rememberInfiniteTransition(label = "splashIdle")
    val floatDistance = with(density) { 6.dp.toPx() }
    val idleTranslation by infinite.animateFloat(
        initialValue = -floatDistance,
        targetValue = floatDistance,
        animationSpec = infiniteRepeatable(
            animation = tween(SplashTokens.IdleMillis, easing = SineInOut),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascotFloat",
    )
    val backgroundAmount = state.glowAlpha.value

    Box(modifier = Modifier.fillMaxSize().background(SplashTokens.Background).alpha(state.exitAlpha.value)) {
        Image(
            painter = painterResource(R.drawable.splash_background),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .alpha(backgroundAmount)
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier
                            .graphicsLayer {
                                scaleX = SplashTokens.BlurredBackgroundScale
                                scaleY = SplashTokens.BlurredBackgroundScale
                            }
                            .blur(SplashTokens.BackgroundBlur, BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    },
                ),
        )

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = SplashTokens.MaxWidth.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
        ) {
            val mascotSize = minOf(maxWidth * SplashTokens.MascotWidthFraction, SplashTokens.MascotMax)
            val mascotCenterY = maxHeight * SplashTokens.MascotCenterYFraction
            val mascotTop = (mascotCenterY - mascotSize / 2).coerceAtLeast(0.dp)
            val frostSize = mascotSize * SplashTokens.FrostSizeScale
            val frostTop = (mascotCenterY - frostSize / 2).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = frostTop)
                    .size(frostSize)
                    .alpha(state.frostAlpha.value)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                0f to SplashTokens.FrostColor.copy(alpha = SplashTokens.FrostCenterAlpha),
                                0.55f to SplashTokens.FrostColor.copy(alpha = SplashTokens.FrostMidAlpha),
                                1f to Color.Transparent,
                                center = center,
                                radius = size.minDimension / 2f,
                            ),
                            center = center,
                            radius = size.minDimension / 2f,
                        )
                    },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = mascotTop),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Mascot(
                    size = mascotSize,
                    contentDescription = stringResource(R.string.pico_mascot_content_description),
                    modifier = Modifier
                        .offset { IntOffset(0, if (reducedMotion) 0 else idleTranslation.roundToInt()) }
                        .graphicsLayer {
                            scaleX = state.mascotScale.value
                            scaleY = state.mascotScale.value
                            alpha = state.mascotAlpha.value
                        },
                )
                Spacer(Modifier.height(SplashTokens.TextGap))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = TextStyle(
                            fontFamily = AppFonts.Brand,
                            fontSize = 44.sp,
                            lineHeight = 52.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = Color.White,
                        ),
                        modifier = Modifier
                            .offset { IntOffset(0, state.textOffset.value.dp.roundToPx()) }
                            .alpha(state.textAlpha.value),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF050705, widthDp = 412, heightDp = 892)
@Composable
private fun SplashPreview() {
    PicoTheme { SplashContent(state = SplashState.finalState(), reducedMotion = true) }
}

@Preview(showBackground = true, backgroundColor = 0xFF050705, widthDp = 360, heightDp = 800)
@Composable
private fun SplashSmallPreview() {
    PicoTheme { SplashContent(state = SplashState.finalState(), reducedMotion = true) }
}
