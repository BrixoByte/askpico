package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.askpico.pico.data.AppLanguage
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.data.PicoNotifications
import com.askpico.pico.data.VoiceOption
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoGroupCard
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoListRow
import com.askpico.pico.ui.designsystem.SettingsToggleRow
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.picoSettingsRowMinHeight
import com.askpico.pico.ui.theme.PicoTheme
import com.askpico.pico.ui.designsystem.PicoColors

private enum class SettingsPanel { LANGUAGE, VOICE_LANGUAGE, DISPLAY_LANGUAGE, THEME, VOICE, PERMISSIONS, ALARMS }

@Composable
private fun themeLabel(theme: AppThemeOption): String = when (theme) {
    AppThemeOption.DARK -> stringResource(R.string.theme_dark)
    AppThemeOption.SYSTEM -> stringResource(R.string.theme_system)
    AppThemeOption.LIGHT -> stringResource(R.string.theme_light)
}

@Composable
private fun voiceLabel(voice: VoiceOption): String = when (voice) {
    VoiceOption.PICO -> stringResource(R.string.voice_pico)
    VoiceOption.CALM -> stringResource(R.string.voice_calm)
    VoiceOption.BRIGHT -> stringResource(R.string.voice_bright)
}

/** Reduced settings sheet: only app appearance, voice, simple toggles and permissions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val viewModel = rememberSettingsViewModel()
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkActive = settings.theme == AppThemeOption.DARK || (settings.theme == AppThemeOption.SYSTEM && systemDark)
    var panel by remember { mutableStateOf<SettingsPanel?>(null) }
    val themeOptions = listOf(themeLabel(AppThemeOption.DARK), themeLabel(AppThemeOption.SYSTEM), themeLabel(AppThemeOption.LIGHT))
    val voiceOptions = listOf(voiceLabel(VoiceOption.PICO), voiceLabel(VoiceOption.CALM), voiceLabel(VoiceOption.BRIGHT))

    PicoSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space14),
        ) {
            Text(text = stringResource(R.string.settings), style = AppTypography.Heading)
            PicoGroupCard {
                PicoListRow(
                    PicoIcons.Language,
                    stringResource(R.string.app_language),
                    onClick = { panel = SettingsPanel.LANGUAGE },
                    trailing = settings.language.label,
                )
                PicoListRow(
                    PicoIcons.Translate,
                    stringResource(R.string.voice_language),
                    onClick = { panel = SettingsPanel.VOICE_LANGUAGE },
                    trailing = voiceLanguages.firstOrNull { it.tag == settings.voiceLanguage }?.label ?: "English",
                )
                PicoListRow(
                    PicoIcons.Translate,
                    stringResource(R.string.chat_display_language),
                    onClick = { panel = SettingsPanel.DISPLAY_LANGUAGE },
                    trailing = displayLanguageLabel(settings.displayLanguage),
                )
                PicoListRow(
                    if (darkActive) PicoIcons.DarkMode else PicoIcons.LightMode,
                    stringResource(R.string.theme),
                    onClick = { panel = SettingsPanel.THEME },
                    trailing = themeLabel(settings.theme),
                )
                PicoListRow(
                    PicoIcons.VoiceOver,
                    stringResource(R.string.voice),
                    onClick = { panel = SettingsPanel.VOICE },
                    trailing = voiceLabel(settings.voice),
                    showDivider = false,
                )
            }
            PicoGroupCard {
                SettingsToggleRow(PicoIcons.Notifications, stringResource(R.string.notifications), settings.notificationsEnabled, viewModel::setNotifications)
                SettingsToggleRow(PicoIcons.Vibration, stringResource(R.string.haptics), settings.hapticsEnabled, viewModel::setHaptics)
                SettingsToggleRow(PicoIcons.VolumeUp, stringResource(R.string.sound_effects), settings.soundEffectsEnabled, viewModel::setSoundEffects, showDivider = false)
            }
            PicoGroupCard {
                PicoListRow(
                    PicoIcons.Notifications,
                    "Alarms",
                    onClick = { panel = SettingsPanel.ALARMS },
                    showDivider = false,
                )
            }
            PicoGroupCard {
                PicoListRow(
                    PicoIcons.Lock,
                    stringResource(R.string.permissions),
                    onClick = { panel = SettingsPanel.PERMISSIONS },
                    showDivider = false,
                )
            }
        }
    }

    when (panel) {
        SettingsPanel.LANGUAGE -> ChoiceSheet(
            title = stringResource(R.string.app_language),
            options = AppLanguage.entries.map { it.label },
            selected = settings.language.label,
            onSelect = { label ->
                AppLanguage.entries.firstOrNull { it.label == label }?.let {
                    viewModel.setLanguage(it)
                    PicoNotifications.refreshChannels(context)
                }
                panel = null
            },
            onDismiss = { panel = null },
        )
        SettingsPanel.VOICE_LANGUAGE -> ChoiceSheet(
            title = stringResource(R.string.voice_language),
            options = voiceLanguages.map { it.label },
            selected = voiceLanguages.firstOrNull { it.tag == settings.voiceLanguage }?.label ?: "English",
            onSelect = { label ->
                voiceLanguages.firstOrNull { it.label == label }?.let { viewModel.setVoiceLanguage(it.tag) }
                panel = null
            },
            onDismiss = { panel = null },
        )
        SettingsPanel.DISPLAY_LANGUAGE -> ChoiceSheet(
            title = stringResource(R.string.chat_display_language),
            options = displayLanguages.map { it.label },
            selected = displayLanguageLabel(settings.displayLanguage),
            onSelect = { label ->
                displayLanguages.firstOrNull { it.label == label }?.let { viewModel.setDisplayLanguage(it.tag) }
                panel = null
            },
            onDismiss = { panel = null },
        )
        SettingsPanel.THEME -> ChoiceSheet(
            title = stringResource(R.string.theme),
            options = themeOptions,
            selected = themeLabel(settings.theme),
            onSelect = { label ->
                AppThemeOption.entries.getOrNull(themeOptions.indexOf(label))?.let(viewModel::setTheme)
                panel = null
            },
            onDismiss = { panel = null },
        )
        SettingsPanel.VOICE -> ChoiceSheet(
            title = stringResource(R.string.voice),
            options = voiceOptions,
            selected = voiceLabel(settings.voice),
            onSelect = { label ->
                VoiceOption.entries.getOrNull(voiceOptions.indexOf(label))?.let(viewModel::setVoice)
                panel = null
            },
            onDismiss = { panel = null },
        )
        SettingsPanel.ALARMS -> AlarmsSheet(onDismiss = { panel = null })
        SettingsPanel.PERMISSIONS -> PermissionsSheet(onDismiss = { panel = null })
        null -> Unit
    }
}

/** Unified runtime-permission sheet. Android does not let apps revoke permissions directly;
 * turning an allowed permission off opens the correct system settings screen. */
@Composable
fun PermissionsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    fun micGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    fun notificationsGranted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    var micAllowed by remember { mutableStateOf(micGranted()) }
    var notificationsAllowed by remember { mutableStateOf(notificationsGranted()) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notificationsAllowed = it }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micAllowed = micGranted()
                notificationsAllowed = notificationsGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Space14)) {
            Text(text = stringResource(R.string.permissions), style = AppTypography.Heading)
            Text(
                text = stringResource(R.string.permissions_system_note),
                style = AppTypography.Body,
                color = PicoColors.current.TextSecondary,
            )
            PicoGroupCard {
                SettingsToggleRow(
                    PicoIcons.Mic,
                    stringResource(R.string.microphone),
                    micAllowed,
                    { enabled ->
                        when {
                            enabled && !micAllowed -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            else -> openAppSettings(context)
                        }
                    },
                )
                SettingsToggleRow(
                    PicoIcons.Notifications,
                    stringResource(R.string.notifications_permission),
                    notificationsAllowed,
                    { enabled ->
                        when {
                            enabled && !notificationsAllowed && Build.VERSION.SDK_INT >= 33 -> notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else -> openAppSettings(context)
                        }
                    },
                    showDivider = false,
                )
            }
        }
    }
}


/** Radio-style option list shared by settings and the compact Home language picker. */
@Composable
fun ChoiceList(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    PicoGroupCard {
        options.forEachIndexed { index, option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = picoSettingsRowMinHeight())
                    .pressClickable(AppShapes.Card) { onSelect(option) }
                    .padding(start = AppDimens.SettingsHorizontalPadding + AppDimens.Space8, end = AppDimens.SettingsHorizontalPadding + AppDimens.Space8, top = AppDimens.SettingsVerticalPadding, bottom = AppDimens.SettingsVerticalPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = option, style = AppTypography.Body, modifier = Modifier.weight(1f))
                if (option == selected) {
                    Icon(painterResource(PicoIcons.Check), contentDescription = null, tint = PicoColors.current.PrimaryOnLight)
                }
            }
            if (index != options.lastIndex) Spacer(Modifier.height(AppDimens.StrokeThin))
        }
    }
}

/** Shared radio-style picker used by every settings choice row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceSheet(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space10),
        ) {
            Text(text = title, style = AppTypography.Heading)
            ChoiceList(options = options, selected = selected, onSelect = onSelect)
        }
    }
}

data class DisplayLanguage(val label: String, val tag: String)

/** Chat display languages (spec M24): translation target en/ur/hi/ar, separate from UI and voice. */
val displayLanguages = listOf(
    DisplayLanguage("English", "en"),
    DisplayLanguage("اردو", "ur"),
    DisplayLanguage("हिन्दी", "hi"),
    DisplayLanguage("العربية", "ar"),
)

private fun displayLanguageLabel(tag: String): String =
    displayLanguages.firstOrNull { it.tag == tag }?.label ?: "English"

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Composable
private fun SettingsPreview() {
    PicoTheme { SettingsSheet(onDismiss = {}) }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Composable
private fun SettingsRtlPreview() {
    PicoTheme { SettingsSheet(onDismiss = {}) }
}
