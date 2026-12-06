package com.askpico.pico.ui.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.askpico.pico.ui.theme.AppDimens

object PicoIcons {
    val HomeOutline = com.askpico.pico.R.drawable.ic_home_rounded_outline
    val HomeFill = com.askpico.pico.R.drawable.ic_home_rounded_fill
    val ChatOutline = com.askpico.pico.R.drawable.ic_chat_rounded_outline
    val ChatFill = com.askpico.pico.R.drawable.ic_chat_rounded_fill
    val PersonOutline = com.askpico.pico.R.drawable.ic_person_rounded_outline
    val PersonFill = com.askpico.pico.R.drawable.ic_person_rounded_fill
    val Settings = com.askpico.pico.R.drawable.ic_settings_rounded
    val Language = com.askpico.pico.R.drawable.ic_language_rounded
    val Back = com.askpico.pico.R.drawable.ic_arrow_back_rounded
    val Mic = com.askpico.pico.R.drawable.ic_mic_rounded
    val Notifications = com.askpico.pico.R.drawable.ic_notifications_rounded
    val Edit = com.askpico.pico.R.drawable.ic_edit_rounded
    val Search = com.askpico.pico.R.drawable.ic_search_rounded
    val More = com.askpico.pico.R.drawable.ic_more_vert_rounded
    val Delete = com.askpico.pico.R.drawable.ic_delete_rounded
    val DoneAll = com.askpico.pico.R.drawable.ic_done_all_rounded
    val Plan = com.askpico.pico.R.drawable.ic_plan_rounded
    val Memory = com.askpico.pico.R.drawable.ic_memory_rounded
    val Archive = com.askpico.pico.R.drawable.ic_archive_rounded
    val Help = com.askpico.pico.R.drawable.ic_help_rounded
    val Logout = com.askpico.pico.R.drawable.ic_logout_rounded
    val Mail = com.askpico.pico.R.drawable.ic_mail_rounded
    val Lock = com.askpico.pico.R.drawable.ic_lock_rounded
    val Check = com.askpico.pico.R.drawable.ic_check_rounded
    val Chevron = com.askpico.pico.R.drawable.ic_chevron_right_rounded
    val DarkMode = com.askpico.pico.R.drawable.ic_dark_mode_rounded
    val LightMode = com.askpico.pico.R.drawable.ic_light_mode_rounded
    val Vibration = com.askpico.pico.R.drawable.ic_vibration_rounded
    val VolumeUp = com.askpico.pico.R.drawable.ic_volume_up_rounded
    val VoiceOver = com.askpico.pico.R.drawable.ic_record_voice_over_rounded
    val Translate = com.askpico.pico.R.drawable.ic_translate_rounded
    val Close = com.askpico.pico.R.drawable.ic_close_rounded
    val Sparkle = com.askpico.pico.R.drawable.ic_sparkle_rounded
    val Visibility = com.askpico.pico.R.drawable.ic_visibility_rounded
    val VisibilityOff = com.askpico.pico.R.drawable.ic_visibility_off_rounded
}

enum class PicoFeatureIcon { STUDY, WORK, WRITING, GENERAL }

/** Thin line feature icons for onboarding purpose cards, including their small lime accents. */
@Composable
fun PicoFeatureLineIcon(type: PicoFeatureIcon, iconSize: Dp, modifier: Modifier = Modifier) {
    val strokeWidth = with(LocalDensity.current) { AppDimens.StrokeIcon.toPx() }
    val ink = PicoColors.current.TextPrimary
    val lime = PicoColors.current.PrimaryOnLight
    Canvas(modifier = modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (type) {
            PicoFeatureIcon.STUDY -> {
                val cap = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.91f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.60f)
                    lineTo(w * 0.09f, h * 0.36f)
                    close()
                }
                drawPath(cap, ink, style = stroke)
                drawLine(ink, Offset(w * 0.28f, h * 0.48f), Offset(w * 0.28f, h * 0.71f), strokeWidth, cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.72f, h * 0.48f), Offset(w * 0.72f, h * 0.71f), strokeWidth, cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.28f, h * 0.71f), Offset(w * 0.50f, h * 0.82f), strokeWidth, cap = StrokeCap.Round)
                drawLine(ink, Offset(w * 0.72f, h * 0.71f), Offset(w * 0.50f, h * 0.82f), strokeWidth, cap = StrokeCap.Round)
                drawLine(lime, Offset(w * 0.82f, h * 0.43f), Offset(w * 0.82f, h * 0.72f), strokeWidth, cap = StrokeCap.Round)
            }
            PicoFeatureIcon.WORK -> {
                drawRoundRect(
                    ink,
                    topLeft = Offset(w * 0.12f, h * 0.30f),
                    size = Size(w * 0.76f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
                    style = stroke,
                )
                val handle = Path().apply {
                    moveTo(w * 0.35f, h * 0.30f)
                    lineTo(w * 0.35f, h * 0.20f)
                    lineTo(w * 0.65f, h * 0.20f)
                    lineTo(w * 0.65f, h * 0.30f)
                }
                drawPath(handle, ink, style = stroke)
                drawLine(lime, Offset(w * 0.50f, h * 0.44f), Offset(w * 0.50f, h * 0.60f), strokeWidth * 1.25f, cap = StrokeCap.Round)
            }
            PicoFeatureIcon.WRITING -> {
                val pencil = Path().apply {
                    moveTo(w * 0.23f, h * 0.72f)
                    lineTo(w * 0.66f, h * 0.29f)
                    lineTo(w * 0.78f, h * 0.41f)
                    lineTo(w * 0.35f, h * 0.84f)
                    lineTo(w * 0.20f, h * 0.87f)
                    close()
                }
                drawPath(pencil, ink, style = stroke)
                drawLine(ink, Offset(w * 0.61f, h * 0.34f), Offset(w * 0.72f, h * 0.46f), strokeWidth, cap = StrokeCap.Round)
                drawLine(lime, Offset(w * 0.24f, h * 0.94f), Offset(w * 0.76f, h * 0.94f), strokeWidth * 1.25f, cap = StrokeCap.Round)
            }
            PicoFeatureIcon.GENERAL -> {
                val radius = CornerRadius(w * 0.08f, w * 0.08f)
                val cell = Size(w * 0.30f, w * 0.30f)
                drawRoundRect(lime, topLeft = Offset(w * 0.14f, h * 0.14f), size = cell, cornerRadius = radius)
                drawRoundRect(ink, topLeft = Offset(w * 0.56f, h * 0.14f), size = cell, cornerRadius = radius, style = stroke)
                drawRoundRect(ink, topLeft = Offset(w * 0.14f, h * 0.56f), size = cell, cornerRadius = radius, style = stroke)
                drawRoundRect(ink, topLeft = Offset(w * 0.56f, h * 0.56f), size = cell, cornerRadius = radius, style = stroke)
            }
        }
    }
}
