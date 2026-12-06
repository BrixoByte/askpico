package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.askpico.pico.di.AppContainer
import com.askpico.pico.voice.VoicePermission
import com.askpico.pico.voice.VoiceSetup
import com.askpico.pico.voice.VoiceStateMachine
import com.askpico.pico.ui.voice.MascotGlow
import com.askpico.pico.tools.ImageCompressTool
import com.askpico.pico.ui.voice.VoiceSetupSheet
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.data.MockRepository
import com.askpico.pico.ui.designsystem.PicoIconButton
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoChip
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import androidx.compose.foundation.isSystemInDarkTheme
import java.util.Calendar
import com.askpico.pico.ui.designsystem.PicoColors

/** Time-of-day greeting. */
@Composable
fun greetingFor(hour: Int): String = when (hour) {
    in 5..11 -> stringResource(R.string.good_morning)
    in 12..16 -> stringResource(R.string.good_afternoon)
    else -> stringResource(R.string.good_evening)
}

/** Home: large centered mascot, hold-anywhere voice gesture, and floating-navigation-safe overlay controls. */
@Composable
fun HomeScreen() {
    val session by MockRepository.session.collectAsState()
    val context = LocalContext.current
    val voice = remember { AppContainer.instance.voiceController }
    val voiceUi by voice.ui.collectAsState()
    val settingsViewModel = rememberSettingsViewModel()
    val homeSettings by settingsViewModel.settings.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        voice.init()
        voice.speakLanguage = com.askpico.pico.data.LocalSettingsRepository(context.applicationContext).load().voiceLanguage
    }
    var micRationaleOpen by remember { mutableStateOf(false) }
    var micDeniedOpen by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            voice.onHoldStart(micGranted = true)
        } else {
            micDeniedOpen = true
        }
    }
    // Image compression flow: a voice request sets pendingCompressPick; the picker opens here.
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val compressed = ImageCompressTool.compress(context, uri)
            if (compressed != null) {
                val repo = AppContainer.instance.chatRepository
                val conversation = repo.ensureConversation(voice.activeConversationId, "Compressed photo", homeSettings.language)
                val now = System.currentTimeMillis()
                val time = java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date(now))
                repo.appendLocalMessage(
                    conversation.id,
                    com.askpico.pico.data.Message(
                        fromUser = false,
                        text = context.getString(R.string.photo_compressed),
                        time = time,
                        createdAt = now,
                        imageUri = compressed.toString(),
                        toolLabel = "compress",
                    ),
                )
            }
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // Polling-free: the flag is read when the state machine returns to idle/speaking.
        snapshotFlow { voice.pendingCompressPick }.collect { pending ->
            if (pending) {
                voice.pendingCompressPick = false
                imagePicker.launch("image/*")
            }
        }
    }
    val listening = voiceUi.state == VoiceStateMachine.State.LISTENING
    var languageOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val greeting = greetingFor(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    val name = session.name.ifBlank { stringResource(R.string.guest) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) voice.onAppBackground()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val float = rememberInfiniteTransition(label = "float")
    val offsetY by float.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(animation = tween(2600), repeatMode = RepeatMode.Reverse),
        label = "offsetY",
    )
    val listenScale by animateFloatAsState(
        targetValue = if (listening) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 420f),
        label = "listenScale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = AppDimens.ScreenBottomClearance),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = AppDimens.HomeHeaderClearance)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            when {
                                voiceUi.state == VoiceStateMachine.State.SPEAKING ||
                                    voiceUi.state == VoiceStateMachine.State.THINKING -> voice.onInterrupt()
                                VoicePermission.granted(context) -> voice.onHoldStart(micGranted = true)
                                else -> micRationaleOpen = true
                            }
                            tryAwaitRelease()
                            voice.onRelease()
                        },
                        onTap = {
                            if (voiceUi.state == VoiceStateMachine.State.SPEAKING) voice.onInterrupt()
                        },
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val mascotSize = maxWidth * AppDimens.HomeMascotFraction
                Box(
                    modifier = Modifier.graphicsLayer {
                        translationY = offsetY
                        scaleX = listenScale
                        scaleY = listenScale
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    MascotGlow(
                        state = voiceUi.state,
                        amplitude = voiceUi.amplitude,
                        speakingPulse = true,
                        modifier = Modifier.height(mascotSize * 1.3f).fillMaxWidth(),
                    )
                    Mascot(
                        size = mascotSize,
                        contentDescription = stringResource(R.string.pico_voice_hold_and_speak),
                    )
                }
            }

            Spacer(Modifier.height(AppDimens.HomeGreetingGap))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppDimens.HomeGreetingHorizontal),
            ) {
                Text(
                    text = greeting,
                    style = AppTypography.Display,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = name,
                    style = AppTypography.Display.copy(
                        textDirection = if (name.any { it in 'A'..'Z' || it in 'a'..'z' }) TextDirection.Ltr else TextDirection.Content,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(AppDimens.HomeSubtitleGap))
            val hintText = when (voiceUi.state) {
                VoiceStateMachine.State.LISTENING ->
                    voiceUi.partialTranscript.ifBlank { stringResource(R.string.listening) }
                VoiceStateMachine.State.THINKING -> stringResource(R.string.thinking)
                VoiceStateMachine.State.SPEAKING -> stringResource(R.string.tap_to_stop)
                VoiceStateMachine.State.ERROR -> when (voiceUi.error) {
                    VoiceStateMachine.ErrorReason.NO_INTERNET, VoiceStateMachine.ErrorReason.NETWORK -> stringResource(R.string.internet_needed)
                    VoiceStateMachine.ErrorReason.MIC_DENIED -> stringResource(R.string.mic_denied_settings)
                    else -> stringResource(R.string.voice_error_try_again)
                }
                else -> stringResource(R.string.hold_anywhere_and_speak)
            }
            Text(
                text = hintText,
                style = AppTypography.Body,
                color = PicoColors.current.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppDimens.ScreenHorizontal),
            )
            Spacer(Modifier.weight(1.2f))
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = AppDimens.ScreenHorizontal, vertical = AppDimens.ScreenVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PicoIconButton(PicoIcons.Language, stringResource(R.string.language), onClick = { languageOpen = true })
            Spacer(Modifier.weight(1f))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                PicoChip(
                    text = stringResource(R.string.app_name),
                leading = {
                    Icon(
                        painterResource(PicoIcons.Sparkle),
                        contentDescription = null,
                        tint = PicoColors.current.PrimaryOnLight,
                        modifier = Modifier.height(AppDimens.IconSmall),
                    )
                },
                )
            }
            Spacer(Modifier.weight(1f))
            // Direct dark/light toggle (owner request): the profile tab stays in the bottom bar.
            val systemDark = isSystemInDarkTheme()
            val darkActive = homeSettings.theme == AppThemeOption.DARK ||
                homeSettings.theme == AppThemeOption.SYSTEM && systemDark
            PicoIconButton(
                if (darkActive) PicoIcons.LightMode else PicoIcons.DarkMode,
                stringResource(if (darkActive) R.string.theme_light else R.string.theme_dark),
                onClick = { settingsViewModel.setTheme(if (darkActive) AppThemeOption.LIGHT else AppThemeOption.DARK) },
            )
        }
    }

    if (languageOpen) {
        HomeLanguageSheet(onDismiss = { languageOpen = false })
    }

    if (micRationaleOpen) {
        MicRationaleSheet(
            onAllow = {
                micRationaleOpen = false
                permissionLauncher.launch(VoicePermission.RECORD)
            },
            onNotNow = { micRationaleOpen = false },
            onDismiss = { micRationaleOpen = false },
        )
    }

    if (micDeniedOpen) {
        MicDeniedSheet(
            onOpenSettings = {
                micDeniedOpen = false
                context.startActivity(VoicePermission.settingsIntent(context))
            },
            onDismiss = { micDeniedOpen = false },
        )
    }

    val pendingNative by voice.pendingNative.collectAsState()
    pendingNative?.let { pending ->
        NativeConfirmSheet(
            question = pending.question,
            onConfirm = { voice.confirmNativeAction() },
            onCancel = { voice.cancelNativeAction() },
            onDismiss = { voice.cancelNativeAction() },
        )
    }

    if (voiceUi.state == VoiceStateMachine.State.NEEDS_SETUP) {
        VoiceSetupSheet(
            urdu = voice.speakLanguage.startsWith("ur"),
            onDownload = {
                runCatching { context.startActivity(VoiceSetup.installIntent()) }
            },
            onTryAgain = {
                voice.init()
                voice.onSetupResolved(ready = true)
            },
            onLater = { voice.onSetupResolved(ready = false) },
            onDismiss = { voice.onSetupResolved(ready = false) },
        )
    }
}

private fun formatTimerRemaining(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** First-hold mic explanation (M19): the system popup appears only after this sheet's Allow. */
@Composable
private fun MicRationaleSheet(onAllow: () -> Unit, onNotNow: () -> Unit, onDismiss: () -> Unit) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(AppDimens.Space8))
            Text(text = stringResource(R.string.mic_rationale_title), style = AppTypography.Heading, textAlign = TextAlign.Center)
            Spacer(Modifier.height(AppDimens.Space10))
            Text(
                text = stringResource(R.string.mic_rationale_body),
                style = AppTypography.Body,
                color = PicoColors.current.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppDimens.Space22))
            com.askpico.pico.ui.designsystem.PicoPrimaryButton(text = stringResource(R.string.allow), onClick = onAllow)
            Spacer(Modifier.height(AppDimens.Space10))
            com.askpico.pico.ui.designsystem.PicoSecondaryButton(text = stringResource(R.string.not_now), onClick = onNotNow)
            Spacer(Modifier.height(AppDimens.Space16))
        }
    }
}

/** Denied mic, possibly with don't-ask-again: the only way back is system Settings. */
@Composable
private fun MicDeniedSheet(onOpenSettings: () -> Unit, onDismiss: () -> Unit) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(AppDimens.Space8))
            Text(text = stringResource(R.string.microphone_needed_for_voice), style = AppTypography.Heading, textAlign = TextAlign.Center)
            Spacer(Modifier.height(AppDimens.Space10))
            Text(
                text = stringResource(R.string.mic_denied_settings),
                style = AppTypography.Body,
                color = PicoColors.current.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppDimens.Space22))
            com.askpico.pico.ui.designsystem.PicoPrimaryButton(text = stringResource(R.string.open_settings), onClick = onOpenSettings)
            Spacer(Modifier.height(AppDimens.Space10))
            com.askpico.pico.ui.designsystem.PicoSecondaryButton(text = stringResource(R.string.not_now), onClick = onDismiss)
            Spacer(Modifier.height(AppDimens.Space16))
        }
    }
}

/** Compact language picker opened from the Home globe button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeLanguageSheet(onDismiss: () -> Unit) {
    val viewModel = rememberSettingsViewModel()
    val settings by viewModel.settings.collectAsState()
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column {
            Text(text = stringResource(R.string.language), style = com.askpico.pico.ui.theme.AppTypography.Heading)
            Spacer(Modifier.height(AppDimens.Space14))
            ChoiceList(
                options = AppLanguage.entries.map { it.label },
                selected = settings.language.label,
                onSelect = { label ->
                    AppLanguage.entries.firstOrNull { it.label == label }?.let(viewModel::setLanguage)
                    onDismiss()
                },
            )
            Spacer(Modifier.height(AppDimens.Space24))
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun HomePreview360() {
    PicoTheme { HomeScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Composable
private fun HomePreview412() {
    PicoTheme { HomeScreen() }
}

/** Native mini-feature confirm step (spec 7): nothing launches until the user taps Confirm. */
@Composable
private fun NativeConfirmSheet(question: String, onConfirm: () -> Unit, onCancel: () -> Unit, onDismiss: () -> Unit) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(AppDimens.Space8))
            Text(text = question, style = AppTypography.Heading, textAlign = TextAlign.Center)
            Spacer(Modifier.height(AppDimens.Space22))
            com.askpico.pico.ui.designsystem.PicoPrimaryButton(text = stringResource(R.string.confirm), onClick = onConfirm)
            Spacer(Modifier.height(AppDimens.Space10))
            com.askpico.pico.ui.designsystem.PicoSecondaryButton(text = stringResource(R.string.cancel), onClick = onCancel)
            Spacer(Modifier.height(AppDimens.Space16))
        }
    }
}
