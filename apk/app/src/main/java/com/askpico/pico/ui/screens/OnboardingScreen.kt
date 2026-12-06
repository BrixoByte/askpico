package com.askpico.pico.ui.screens
import android.content.res.Configuration
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build

import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.askpico.pico.R
import com.askpico.pico.data.MockRepository
import com.askpico.pico.ui.designsystem.PicoIconButton
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.designsystem.PicoAutoSizeText
import com.askpico.pico.ui.designsystem.PicoFeatureIcon
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoFeatureLineIcon
import com.askpico.pico.ui.designsystem.PicoTextField
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.PicoSecondaryButton
import com.askpico.pico.ui.designsystem.PicoDotsIndicator
import com.askpico.pico.ui.designsystem.PicoSelectableCard
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import kotlin.math.roundToInt
import com.askpico.pico.ui.designsystem.PicoColors

private enum class OnboardingStep {
    NAME_LANGUAGE,
    PURPOSE,
    MICROPHONE,
    NOTIFICATIONS,
    GUIDE,
    READY,
}

private val onboardingSteps = OnboardingStep.values()

/** Token-driven onboarding. Name/language is first and purpose selection second, matching the target flow. */
@Composable
fun OnboardingScreen() {
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("English") }
    var useCase by remember { mutableStateOf("Study") }
    var nameError by remember { mutableStateOf(false) }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val currentStep = onboardingSteps[step]
    val compactHeight = LocalConfiguration.current.screenHeightDp < 700 || LocalConfiguration.current.locales[0]?.language == "ur"
    val veryCompact = LocalConfiguration.current.screenHeightDp < 650
    val mascotSize = if (veryCompact) AppDimens.OnboardingVeryCompactMascot else if (compactHeight) AppDimens.OnboardingCompactMascot else AppDimens.OnboardingMascot
    val sectionGap = if (veryCompact) AppDimens.OnboardingVeryCompactGap else if (compactHeight) AppDimens.OnboardingCompactGap else AppDimens.SectionSpacing
    val mascotTop = if (veryCompact) AppDimens.OnboardingVeryCompactInset else if (compactHeight) AppDimens.Space8 else AppDimens.OnboardingMascotTop
    val titleTop = if (veryCompact) AppDimens.OnboardingVeryCompactInset else if (compactHeight) AppDimens.Space8 else AppDimens.OnboardingTitleTop
    val settingsViewModel = rememberSettingsViewModel()

    fun finish() = MockRepository.completeOnboarding(name.trim())
    fun advance() {
        if (currentStep == OnboardingStep.NAME_LANGUAGE && name.trim().length < 2) {
            nameError = true
            shakeTrigger++
            return
        }
        if (step < onboardingSteps.lastIndex) step++ else finish()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = AppDimens.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (veryCompact) AppDimens.OnboardingVeryCompactInset else AppDimens.ScreenVertical)
                .heightIn(min = if (veryCompact) AppDimens.OnboardingVeryCompactHeader else AppDimens.OnboardingHeaderHeight),
        ) {
            if (step > 0) {
                PicoIconButton(
                    PicoIcons.Back,
                    stringResource(R.string.back),
                    onClick = { step-- },
                    modifier = Modifier.align(Alignment.CenterStart),
                )
            }
            PicoDotsIndicator(count = onboardingSteps.size, current = step, modifier = Modifier.align(Alignment.Center))
            if (currentStep != OnboardingStep.NAME_LANGUAGE) {
                Text(
                    text = stringResource(R.string.skip),
                    style = AppTypography.Label,
                    color = PicoColors.current.TextSecondary,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .pressClickable(androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)) { finish() }
                        .padding(vertical = AppDimens.Space10),
                )
            }
        }

        Spacer(Modifier.height(mascotTop))
        Mascot(size = mascotSize)
        Spacer(Modifier.height(titleTop))

        Box(modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                when (currentStep) {
                    OnboardingStep.NAME_LANGUAGE -> NameAndLanguageStep(
                        name = name,
                        onNameChange = {
                            name = it
                            nameError = false
                        },
                        language = language,
                        onLanguageChange = {
                            language = it
                            settingsViewModel.setVoiceLanguage(if (it == "اردو") "ur-PK" else "en-US")
                        },
                        showNameError = nameError,
                        shakeTrigger = shakeTrigger,
                        onDone = { advance() },
                        sectionGap = sectionGap,
                    )
                    OnboardingStep.PURPOSE -> PurposeStep(useCase = useCase, onUseCaseChange = { useCase = it })
                    OnboardingStep.MICROPHONE -> MicrophoneStep()
                    OnboardingStep.NOTIFICATIONS -> NotificationsStep()
                    OnboardingStep.GUIDE -> GuideStep()
                    OnboardingStep.READY -> ReadyStep()
                }
            }
        }

        PicoPrimaryButton(
            text = if (step == onboardingSteps.lastIndex) stringResource(R.string.get_started) else stringResource(R.string.next),
            onClick = { advance() },
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = AppDimens.ButtonBottomPadding),
        )
    }
}

@Composable
private fun NameAndLanguageStep(
    name: String,
    onNameChange: (String) -> Unit,
    language: String,
    onLanguageChange: (String) -> Unit,
    showNameError: Boolean,
    shakeTrigger: Int,
    onDone: () -> Unit,
    sectionGap: androidx.compose.ui.unit.Dp,
) {
    val shake = remember { Animatable(0f) }
    val shakeAmplitude = with(LocalDensity.current) { AppDimens.ShakeAmplitude.toPx() }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 320
                    -shakeAmplitude at 55
                    shakeAmplitude at 110
                    -shakeAmplitude * 0.7f at 175
                    shakeAmplitude * 0.45f at 240
                    0f at 320
                },
            )
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PicoAutoSizeText(
            text = stringResource(R.string.what_should_i_call_you),
            style = AppTypography.Title,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(AppDimens.Space8))
        Text(
            text = stringResource(R.string.pico_will_use_your_name_to_greet_you),
            style = AppTypography.Label,
            color = PicoColors.current.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(sectionGap))
        PicoTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.enter_your_name),
            isError = showNameError,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.offset { IntOffset(shake.value.roundToInt(), 0) },
        )
        if (showNameError) {
            Spacer(Modifier.height(AppDimens.Space6))
            Text(
                text = stringResource(R.string.please_enter_your_name),
                style = AppTypography.Caption,
                color = PicoColors.current.Error,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(sectionGap))
        OnboardingTitle(stringResource(R.string.which_language_will_you_speak))
        Spacer(Modifier.height(sectionGap))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.GridGap)) {
            PicoSelectableCard(
                selected = language == "English",
                onClick = { onLanguageChange("English") },
                modifier = Modifier.weight(1f).aspectRatio(1f),
                minHeight = AppDimens.LanguageTileMinHeight,
            ) {
                LanguageTile("English", "A")
            }
            PicoSelectableCard(
                selected = language == "اردو",
                onClick = { onLanguageChange("اردو") },
                modifier = Modifier.weight(1f).aspectRatio(1f),
                minHeight = AppDimens.LanguageTileMinHeight,
            ) {
                LanguageTile("اردو", "ا", urdu = true)
            }
        }
    }
}

@Composable
private fun PurposeStep(useCase: String, onUseCaseChange: (String) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OnboardingTitle(stringResource(R.string.what_will_you_use_pico_for))
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.GridGap)) {
            UseCaseCard(stringResource(R.string.study), PicoFeatureIcon.STUDY, useCase == "Study", Modifier.weight(1f)) { onUseCaseChange("Study") }
            UseCaseCard(stringResource(R.string.work), PicoFeatureIcon.WORK, useCase == "Work", Modifier.weight(1f)) { onUseCaseChange("Work") }
        }
        Spacer(Modifier.height(AppDimens.GridGap))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.GridGap)) {
            UseCaseCard(stringResource(R.string.writing), PicoFeatureIcon.WRITING, useCase == "Writing", Modifier.weight(1f)) { onUseCaseChange("Writing") }
            UseCaseCard(stringResource(R.string.general), PicoFeatureIcon.GENERAL, useCase == "General", Modifier.weight(1f)) { onUseCaseChange("General") }
        }
    }
}

@Composable
private fun MicrophoneStep() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(granted) {
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    PermissionImageStep(
        title = stringResource(R.string.microphone_needed_for_voice),
        body = stringResource(R.string.press_and_hold_anywhere_on_the_home_screen_t),
        image = R.drawable.onboarding_mic,
        imageDescription = stringResource(R.string.microphone_permission_illustration),
        actionGranted = granted,
        onAction = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
    )
}

@Composable
private fun NotificationsStep() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(granted) {
        if (!granted && !asked && Build.VERSION.SDK_INT >= 33) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    PermissionImageStep(
        title = stringResource(R.string.stay_in_the_loop),
        body = stringResource(R.string.pico_can_notify_you_when_a_long_answer_is_re),
        image = R.drawable.onboarding_notifications,
        imageDescription = stringResource(R.string.notification_permission_illustration),
        actionGranted = granted,
        onAction = {
            if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
    )
}

@Composable
private fun PermissionImageStep(
    title: String,
    body: String,
    image: Int,
    imageDescription: String,
    actionGranted: Boolean? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnboardingTitle(title)
        Spacer(Modifier.height(AppDimens.OnboardingBodyTop))
        OnboardingBody(body)
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(image),
                contentDescription = imageDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(AppDimens.OnboardingPermissionImageFraction),
            )
        }
        if (actionGranted != null) {
            Spacer(Modifier.height(AppDimens.Space12))
            PicoSecondaryButton(
                text = stringResource(if (actionGranted) R.string.allowed else R.string.allow),
                onClick = onAction,
                enabled = !actionGranted,
            )
        }
    }
}

@Composable
private fun GuideStep() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OnboardingTitle(stringResource(R.string.how_to_get_started))
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        GuideLine(stringResource(R.string.view_past_conversations_in_the_chat_tab))
        GuideLine(stringResource(R.string.choose_auto_quick_smart_or_deep))
        GuideLine(stringResource(R.string.on_home_press_and_hold_anywhere_then_speak))
    }
}

@Composable
private fun ReadyStep() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OnboardingTitle(stringResource(R.string.let_s_go))
        Spacer(Modifier.height(AppDimens.OnboardingBodyTop))
        OnboardingBody(stringResource(R.string.your_setup_is_complete_start_talking_to_pico))
    }
}

@Composable
private fun OnboardingTitle(text: String) {
    val compactHeight = LocalConfiguration.current.screenHeightDp < 700 || LocalConfiguration.current.locales[0]?.language == "ur"
    PicoAutoSizeText(
        text = text,
        style = AppTypography.Title,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OnboardingBody(text: String) {
    Text(
        text = text,
        style = AppTypography.Body,
        color = PicoColors.current.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LanguageTile(title: String, glyph: String, urdu: Boolean = false) {
    val urduActive = LocalConfiguration.current.locales[0]?.language == "ur"
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (urduActive) AppDimens.Space8 else AppDimens.Space10),
    ) {
        Box(
            modifier = Modifier
                .size(if (urduActive) 44.dp else AppDimens.LanguageGlyph)
                .background(PicoColors.current.PrimarySoft, androidx.compose.foundation.shape.CircleShape)
                .border(
                    width = AppDimens.StrokeThin,
                    color = PicoColors.current.PrimaryBorder,
                    shape = androidx.compose.foundation.shape.CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                style = if (urdu) {
                    AppTypography.UrduGlyph
                } else {
                    AppTypography.Heading.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                },
                color = PicoColors.current.TextPrimary,
                textAlign = TextAlign.Center,
            )
        }
        PicoAutoSizeText(
            text = title,
            style = if (urdu) AppTypography.UrduLabel else AppTypography.BodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = if (urdu) Modifier.padding(bottom = AppDimens.Space8) else Modifier,
        )
    }
}

@Composable
private fun UseCaseCard(
    label: String,
    icon: PicoFeatureIcon,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    PicoSelectableCard(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        minHeight = AppDimens.PurposeCardHeight,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppDimens.CardContentGap),
        ) {
            PicoFeatureLineIcon(type = icon, iconSize = AppDimens.CardIcon)
            PicoAutoSizeText(text = label, style = AppTypography.BodyMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun GuideLine(text: String) {
    Text(
        text = "• $text",
        style = AppTypography.Body,
        color = PicoColors.current.TextSecondary,
        modifier = Modifier.fillMaxWidth().padding(vertical = AppDimens.Space8),
    )
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun OnboardingPreview360() {
    PicoTheme { OnboardingScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Composable
private fun OnboardingPreview412() {
    PicoTheme { OnboardingScreen() }
}
