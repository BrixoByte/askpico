package com.askpico.pico.ui.theme

import android.os.Build
import android.util.Log
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.askpico.pico.BuildConfig
import com.askpico.pico.R
import android.graphics.Typeface as AndroidTypeface
import android.graphics.fonts.Font as AndroidFont
import android.graphics.fonts.FontFamily as AndroidFontFamily
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.ui.designsystem.DarkPicoColors
import com.askpico.pico.ui.designsystem.LightPicoColors
import com.askpico.pico.ui.designsystem.LocalPicoColors
import com.askpico.pico.ui.designsystem.PicoColorTokens
import com.askpico.pico.ui.designsystem.PicoColors

object AppDimens {
    val ScreenHorizontal = 20.dp
    val ScreenVertical = 12.dp
    val ScreenTop = 12.dp
    val SectionSpacing = 24.dp
    val CardPadding = 16.dp
    val GridGap = 12.dp

    val CircleButton = 44.dp
    val CircleButtonIcon = 22.dp
    val AccentButton = 48.dp
    val Icon = 24.dp
    val IconSmall = 18.dp
    val CardIcon = 36.dp
    val CheckBadge = 22.dp
    val CheckIcon = 14.dp
    val CheckInset = 8.dp

    val ButtonHeight = 56.dp
    val ButtonHorizontalMargin = 20.dp
    val ButtonBottomPadding = 24.dp
    val FieldHeight = 56.dp
    val SearchHeight = 56.dp

    val BottomBarHeight = 64.dp
    val BottomBarHorizontalMargin = 20.dp
    val BottomBarBottomMargin = 12.dp
    val BottomBarIcon = 26.dp
    val BottomBarBadge = 18.dp
    val BottomBarBadgeOffset = 8.dp
    val BottomBarUnderlineWidth = 20.dp
    val BottomBarUnderlineHeight = 3.dp

    val HomeMascotFraction = 0.58f
    val HomeHeaderClearance = 68.dp
    val HomeGreetingHorizontal = 24.dp
    val MascotArtworkScale = 1.35f
    val HomeMascotMin = 220.dp
    val HomeGreetingGap = 36.dp
    val HomeSubtitleGap = 12.dp

    val OnboardingMascot = 100.dp
    val OnboardingCompactMascot = 72.dp
    val OnboardingVeryCompactMascot = 56.dp
    val OnboardingVeryCompactHeader = 32.dp
    val OnboardingVeryCompactGap = 8.dp
    val OnboardingCompactGap = 16.dp
    val OnboardingVeryCompactInset = 4.dp
    val LanguageTileMinHeight = 120.dp
    val SegmentMinHeight = 44.dp
    val OnboardingHeaderHeight = 44.dp
    val OnboardingMascotTop = 24.dp
    val OnboardingTitleTop = 20.dp
    val OnboardingBodyTop = 14.dp
    val LanguageTileHeight = 150.dp
    val PurposeCardHeight = 158.dp
    val PurposeCardRatio = 0.85f
    val DotActive = 8.dp
    val DotInactive = 6.dp
    val DotGap = 7.dp

    val ChatAvatar = 36.dp
    val ChatImageWidth = 100.dp
    val ChatImageHeight = 88.dp
    val ChatBubbleRadius = 22.dp
    val ChatListCardRadius = 20.dp
    val TipBarWidth = 3.dp
    val TipBarHeight = 44.dp
    val UnreadDot = 8.dp
    val TimeGap = 6.dp

    val ProfileAvatarOuter = 120.dp
    val ProfileAvatar = 96.dp
    val SettingsIcon = 22.dp
    val SettingsDividerInset = 56.dp
    val GroupSpacing = 16.dp

    val StrokeThin = 1.dp
    val StrokeSelected = 2.dp
    val StrokeIcon = 1.5.dp

    val Space2 = 2.dp
    val Space3 = 3.dp
    val Space4 = 4.dp
    val Space6 = 6.dp
    val Space8 = 8.dp
    val Space10 = 10.dp
    val Space12 = 12.dp
    val Space14 = 14.dp
    val Space16 = 16.dp
    val Space18 = 18.dp
    val Space20 = 20.dp
    val Space22 = 22.dp
    val Space24 = 24.dp
    val Space28 = 28.dp
    val Space32 = 32.dp
    val Space36 = 36.dp
    val Space40 = 40.dp

    val BottomBarIconBox = 32.dp
    val PillHorizontalPadding = 16.dp
    val PillVerticalPadding = 10.dp
    val SettingsHorizontalPadding = 18.dp
    val SettingsVerticalPadding = 12.dp
    val SettingsRowMinHeight = 56.dp
    val SwitchTrackWidth = 52.dp
    val SwitchTrackHeight = 32.dp
    val SwitchThumb = 24.dp
    val SwitchPadding = 4.dp
    val SettingsChevron = 20.dp
    val SelectableVerticalPadding = 20.dp
    val SelectableHorizontalPadding = 12.dp
    val LanguageGlyph = 52.dp
    val VoiceRingStroke = 4.dp
    val ScreenBottomClearance = 112.dp
    val OnboardingContentGap = 28.dp
    val CardContentGap = 14.dp
    val Bullet = 6.dp
    val StepIcon = 44.dp
    val OnboardingPermissionImageFraction = 0.70f
    val ShakeAmplitude = 8.dp
    val SearchPopupSlide = 24.dp
    val SearchPopupTop = 18.dp
}

object AppShapes {
    val Card = RoundedCornerShape(22.dp)
    val Field = RoundedCornerShape(16.dp)
    val ChatCard = RoundedCornerShape(20.dp)
    val ChatBubble = RoundedCornerShape(22.dp)
    val Image = RoundedCornerShape(16.dp)
    val Sheet = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    val Pill = RoundedCornerShape(percent = 50)
    val IconButton = CircleShape
}

object AppFonts {
    val Geometric = FontFamily(
        Font(R.font.inter, FontWeight.Normal),
        Font(R.font.inter, FontWeight.Medium),
        Font(R.font.inter, FontWeight.SemiBold),
        Font(R.font.inter, FontWeight.Bold),
        Font(R.font.inter, FontWeight.ExtraBold),
    )
    // Placeholder font resource only: replace res/font/jameel_noori_nastaleeq.ttf with the real font.
    val JameelNooriNastaleeq = FontFamily(
        Font(R.font.jameel_noori_nastaleeq, FontWeight.Normal),
        Font(R.font.jameel_noori_nastaleeq, FontWeight.Medium),
        Font(R.font.jameel_noori_nastaleeq, FontWeight.SemiBold),
        Font(R.font.jameel_noori_nastaleeq, FontWeight.Bold),
    )
    val Urdu = JameelNooriNastaleeq
    val Brand = FontFamily(
        Font(R.font.plus_jakarta_sans_extrabold, FontWeight.ExtraBold),
    )
    val Arabic = FontFamily(
        Font(R.font.noto_sans_arabic, FontWeight.Normal),
        Font(R.font.noto_sans_arabic, FontWeight.Medium),
        Font(R.font.noto_sans_arabic, FontWeight.SemiBold),
        Font(R.font.noto_sans_arabic, FontWeight.Bold),
    )
    val Devanagari = FontFamily(
        Font(R.font.noto_sans_devanagari, FontWeight.Normal),
        Font(R.font.noto_sans_devanagari, FontWeight.Medium),
        Font(R.font.noto_sans_devanagari, FontWeight.SemiBold),
        Font(R.font.noto_sans_devanagari, FontWeight.Bold),
    )
}

private fun androidFamily(resources: android.content.res.Resources, fontRes: Int): AndroidFontFamily {
    val font = AndroidFont.Builder(resources, fontRes).build()
    return AndroidFontFamily.Builder(font).build()
}

private fun urduTypeface(resources: android.content.res.Resources): AndroidTypeface =
    AndroidTypeface.CustomFallbackBuilder(androidFamily(resources, R.font.inter))
        .addCustomFallback(androidFamily(resources, R.font.jameel_noori_nastaleeq))
        .setSystemFallback("sans-serif")
        .build()

/** Single Urdu type-scale adjustment point: body/labels +1sp, titles compacted where needed. */
object UrduTypography {
    enum class Role { TITLE, BODY, LABEL, BUTTON }

    fun size(base: TextUnit, role: Role): TextUnit = when (role) {
        Role.TITLE -> if (base == 28.sp) 26.sp else base
        Role.BODY, Role.LABEL, Role.BUTTON -> (base.value + 1f).sp
    }

    fun lineHeightScale(role: Role): Float = when (role) {
        Role.TITLE -> 1.65f
        Role.BUTTON -> 1.5f
        Role.BODY, Role.LABEL -> 1.7f
    }
}

object AppTypography {
    @Composable
    private fun urdu(): Boolean = LocalConfiguration.current.locales[0]?.language == "ur"

    @Composable
    private fun urduFamily(): FontFamily {
        val resources = LocalContext.current.resources
        return remember(resources) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) FontFamily(urduTypeface(resources))
            else AppFonts.JameelNooriNastaleeq
        }
    }

    @Composable
    private fun family(): FontFamily = when (LocalConfiguration.current.locales[0]?.language) {
        "ur" -> urduFamily()
        "ar" -> AppFonts.Arabic
        "hi" -> AppFonts.Devanagari
        else -> AppFonts.Geometric
    }

    @Composable
    private fun lineHeight(fontSize: TextUnit, role: UrduTypography.Role): TextUnit {
        val multiplier = when (LocalConfiguration.current.locales[0]?.language) {
            "ur" -> UrduTypography.lineHeightScale(role)
            "ar" -> 1.30f
            "hi" -> 1.18f
            else -> 1f
        }
        return fontSize * multiplier
    }

    @Composable
    private fun lineHeightStyle(): LineHeightStyle? = if (urdu()) {
        LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None)
    } else null

    @Composable
    private fun style(
        size: TextUnit,
        weight: FontWeight,
        color: androidx.compose.ui.graphics.Color = PicoColors.current.TextPrimary,
        role: UrduTypography.Role = UrduTypography.Role.BODY,
    ): TextStyle {
        val fontSize = if (urdu()) UrduTypography.size(size, role) else size
        return TextStyle(
            fontFamily = family(),
            fontSize = fontSize,
            lineHeight = lineHeight(fontSize, role),
            lineHeightStyle = lineHeightStyle(),
            fontWeight = weight,
            fontSynthesis = if (urdu()) FontSynthesis.None else null,
            platformStyle = if (urdu()) PlatformTextStyle(includeFontPadding = true) else null,
            color = color,
        )
    }

    val Display: TextStyle
        @Composable get() = style(38.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val Title: TextStyle
        @Composable get() = style(28.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val Heading: TextStyle
        @Composable get() = style(20.sp, FontWeight.SemiBold, role = UrduTypography.Role.TITLE)
    val StepTitle: TextStyle
        @Composable get() = style(24.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val Body: TextStyle
        @Composable get() = style(16.sp, FontWeight.Normal)
    val BodyMedium: TextStyle
        @Composable get() = style(16.sp, FontWeight.Medium)
    val UrduLabel: TextStyle
        @Composable get() = style(16.sp, FontWeight.Bold, role = UrduTypography.Role.LABEL)
    val UrduGlyph: TextStyle
        @Composable get() = style(20.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val Button: TextStyle
        @Composable get() = style(17.sp, FontWeight.Bold, PicoColors.current.OnPrimary, UrduTypography.Role.BUTTON)
    val ProfileName: TextStyle
        @Composable get() = style(26.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val ScreenTitle: TextStyle
        @Composable get() = style(34.sp, FontWeight.Bold, role = UrduTypography.Role.TITLE)
    val ChatHeading: TextStyle
        @Composable get() = style(22.sp, FontWeight.SemiBold, role = UrduTypography.Role.TITLE)
    val Label: TextStyle
        @Composable get() = style(14.sp, FontWeight.Medium, role = UrduTypography.Role.LABEL)
    val Caption: TextStyle
        @Composable get() = style(12.sp, FontWeight.Normal, PicoColors.current.TextSecondary, UrduTypography.Role.LABEL)
}

private fun picoColorScheme(colors: PicoColorTokens) = ColorScheme(
    primary = colors.Primary,
    onPrimary = colors.OnPrimary,
    primaryContainer = colors.SurfaceHigh,
    onPrimaryContainer = colors.TextPrimary,
    inversePrimary = colors.Primary,
    secondary = colors.Primary,
    onSecondary = colors.OnPrimary,
    secondaryContainer = colors.SurfaceHigh,
    onSecondaryContainer = colors.TextSecondary,
    tertiary = colors.Primary,
    onTertiary = colors.OnPrimary,
    tertiaryContainer = colors.SurfaceHigh,
    onTertiaryContainer = colors.TextSecondary,
    background = colors.Background,
    onBackground = colors.TextPrimary,
    surface = colors.Surface,
    onSurface = colors.TextPrimary,
    surfaceVariant = colors.SurfaceHigh,
    onSurfaceVariant = colors.TextSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = colors.TextPrimary,
    inverseOnSurface = colors.Background,
    error = colors.Error,
    onError = colors.OnPrimary,
    errorContainer = colors.SurfaceHigh,
    onErrorContainer = colors.Error,
    outline = colors.Border,
    outlineVariant = colors.Border,
    scrim = Color.Black,
    surfaceBright = colors.SurfaceHigh,
    surfaceDim = colors.Background,
    surfaceContainer = colors.Surface,
    surfaceContainerHigh = colors.SurfaceHigh,
    surfaceContainerHighest = colors.SurfaceHigh,
    surfaceContainerLow = colors.Background,
    surfaceContainerLowest = colors.Background,
)

@Composable
private fun picoType() = Typography(
    displayLarge = AppTypography.Display,
    displayMedium = AppTypography.Display,
    displaySmall = AppTypography.ScreenTitle,
    headlineLarge = AppTypography.Title,
    headlineMedium = AppTypography.Title,
    headlineSmall = AppTypography.Heading,
    titleLarge = AppTypography.Heading,
    titleMedium = AppTypography.BodyMedium,
    titleSmall = AppTypography.Label,
    bodyLarge = AppTypography.Body,
    bodyMedium = AppTypography.Body,
    bodySmall = AppTypography.Caption,
    labelLarge = AppTypography.Label,
    labelMedium = AppTypography.Label,
    labelSmall = AppTypography.Caption,
)

private val PicoShapes = Shapes(
    small = AppShapes.Field,
    medium = AppShapes.Card,
    large = AppShapes.Card,
)


@Composable
fun picoButtonHeight(): androidx.compose.ui.unit.Dp = AppDimens.ButtonHeight

@Composable
fun picoSettingsRowMinHeight(): androidx.compose.ui.unit.Dp = AppDimens.SettingsRowMinHeight

@Composable
fun PicoTheme(themeMode: AppThemeOption = AppThemeOption.SYSTEM, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        AppThemeOption.DARK -> true
        AppThemeOption.LIGHT -> false
        AppThemeOption.SYSTEM -> systemDark
    }
    val colors = if (dark) DarkPicoColors else LightPicoColors
    val urduActive = LocalConfiguration.current.locales[0]?.language == "ur"
    if (BuildConfig.DEBUG && urduActive) {
        LaunchedEffect(context) {
            try {
                ResourcesCompat.getFont(context, R.font.jameel_noori_nastaleeq)
                    ?: Log.w("PicoFonts", "Urdu font resource resolved to null")
            } catch (error: Exception) {
                Log.w("PicoFonts", "Urdu font resource failed to load", error)
            }
        }
    }
    CompositionLocalProvider(LocalPicoColors provides colors) {
        MaterialTheme(
            colorScheme = picoColorScheme(colors),
            typography = picoType(),
            shapes = PicoShapes,
            content = content,
        )
    }
}
