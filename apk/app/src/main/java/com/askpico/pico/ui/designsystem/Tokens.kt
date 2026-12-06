package com.askpico.pico.ui.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Spacing scale approved for layout gaps and padding. Component-specific sizes remain tokens. */
object Spacing {
    val x1 = 4.dp
    val x2 = 8.dp
    val x3 = 12.dp
    val x4 = 16.dp
    val x5 = 20.dp
    val x6 = 24.dp
    val x8 = 32.dp
}

object PicoRadius {
    val small = 12.dp
    val medium = 16.dp
    val large = 20.dp
    val card = 22.dp
    val pill = RoundedCornerShape(percent = 50)
    val circular = CircleShape
}

/** Semantic Pico colors. Property names intentionally match the design-token vocabulary used by screens. */
data class PicoColorTokens(
    val Background: Color,
    val Surface: Color,
    val SurfaceHigh: Color,
    val Border: Color,
    val Primary: Color,
    val PrimaryOnLight: Color,
    val OnPrimary: Color,
    val TextPrimary: Color,
    val TextSecondary: Color,
    val TextTertiary: Color,
    val Error: Color,
    val Badge: Color,
    val OnBadge: Color,
    val PrimaryTint: Color,
    val PrimarySoft: Color,
    val PrimaryBorder: Color,
    val Warning: Color,
    val PopupScrim: Color,
)

val DarkPicoColors = PicoColorTokens(
    Background = Color(0xFF0A0C0A),
    Surface = Color(0xFF151815),
    SurfaceHigh = Color(0xFF1C201C),
    Border = Color(0xFF262A26),
    Primary = Color(0xFFA8F20F),
    PrimaryOnLight = Color(0xFFA8F20F),
    OnPrimary = Color(0xFF0A0C0A),
    TextPrimary = Color(0xFFFFFFFF),
    TextSecondary = Color(0xFF9AA09A),
    TextTertiary = Color(0xFF6B716B),
    Error = Color(0xFFFF4D4D),
    Badge = Color(0xFFE5484D),
    OnBadge = Color(0xFFFFFFFF),
    PrimaryTint = Color(0xFFA8F20F).copy(alpha = 0.15f),
    PrimarySoft = Color(0xFFA8F20F).copy(alpha = 0.12f),
    PrimaryBorder = Color(0xFFA8F20F).copy(alpha = 0.40f),
    Warning = Color(0xFFFBBF24),
    PopupScrim = Color(0xFF0A0C0A).copy(alpha = 0.70f),
)

val LightPicoColors = PicoColorTokens(
    Background = Color(0xFFF6F8F4),
    Surface = Color(0xFFFFFFFF),
    SurfaceHigh = Color(0xFFEEF2EA),
    Border = Color(0xFFDDE3DA),
    Primary = Color(0xFFA8F20F),
    PrimaryOnLight = Color(0xFF4C8A00),
    OnPrimary = Color(0xFF0A0C0A),
    TextPrimary = Color(0xFF0A0C0A),
    TextSecondary = Color(0xFF5C645C),
    TextTertiary = Color(0xFF7A817A),
    Error = Color(0xFFD93636),
    Badge = Color(0xFFE5484D),
    OnBadge = Color(0xFFFFFFFF),
    PrimaryTint = Color(0xFF4C8A00).copy(alpha = 0.10f),
    PrimarySoft = Color(0xFFA8F20F).copy(alpha = 0.22f),
    PrimaryBorder = Color(0xFF4C8A00).copy(alpha = 0.42f),
    Warning = Color(0xFFB45309),
    PopupScrim = Color(0xFFFFFFFF).copy(alpha = 0.75f),
)

val LocalPicoColors = staticCompositionLocalOf { DarkPicoColors }

object PicoColors {
    val current: PicoColorTokens
        @Composable get() = LocalPicoColors.current
}
