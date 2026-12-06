package com.askpico.pico.ui.screens
import android.content.res.Configuration

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.askpico.pico.R
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoTextField
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.SectionHeader
import com.askpico.pico.ui.designsystem.PicoGroupCard
import com.askpico.pico.ui.designsystem.PicoListRow
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.askpico.pico.ui.designsystem.PicoColors
import com.askpico.pico.ui.designsystem.PicoSnackbarHost

private data class Faq(val questionRes: Int, val answerRes: Int)

private val faqs = listOf(
    Faq(R.string.how_do_i_talk_to_pico, R.string.go_to_home_press_and_hold_anywhere_then_spea),
    Faq(R.string.does_pico_save_my_voice, R.string.this_beta_does_not_upload_voice_recordings_f),
    Faq(R.string.why_are_my_chats_sample_conversations, R.string.the_backend_is_not_connected_yet_so_the_app),
    Faq(R.string.can_i_change_the_voice_language, R.string.yes_open_profile_then_settings_then_voice_la),
    Faq(R.string.how_do_i_delete_saved_memory, R.string.open_account_find_data_and_choose_delete_mem),
    Faq(R.string.why_is_dark_mode_always_used, R.string.the_current_design_system_only_has_the_dark),
    Faq(R.string.can_i_use_pico_as_a_guest, R.string.yes_but_account_security_actions_such_as_cha),
)

private enum class HelpMode { MAIN, BUG, FEEDBACK }

/** Help bottom sheet with in-sheet bug and feedback forms. */
@Composable
fun HelpSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(HelpMode.MAIN) }
    var expandedFaq by remember { mutableStateOf(-1) }

    PicoSheet(onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (mode != HelpMode.MAIN) {
                Box(
                    modifier = Modifier
                        .size(AppDimens.Icon)
                        .clip(CircleShape)
                        .pressClickable(CircleShape) { mode = HelpMode.MAIN },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(PicoIcons.Back), contentDescription = stringResource(R.string.back), tint = PicoColors.current.TextPrimary)
                }
            }
            Text(
                text = stringResource(
                    when (mode) {
                        HelpMode.MAIN -> R.string.help_and_bug_report
                        HelpMode.BUG -> R.string.report_a_bug
                        HelpMode.FEEDBACK -> R.string.send_feedback
                    },
                ),
                style = AppTypography.Heading,
                modifier = Modifier.padding(start = if (mode == HelpMode.MAIN) AppDimens.Space4 else AppDimens.Space10),
            )
        }
        Spacer(Modifier.height(AppDimens.Space16))
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            label = "helpSheetMode",
        ) { current ->
            when (current) {
                HelpMode.MAIN -> HelpMain(
                    expandedFaq = expandedFaq,
                    onFaqClick = { expandedFaq = if (expandedFaq == it) -1 else it },
                    onContact = { openSupport(context) },
                    onBug = { mode = HelpMode.BUG },
                    onFeedback = { mode = HelpMode.FEEDBACK },
                )
                HelpMode.BUG -> BugReportForm(onDone = { mode = HelpMode.MAIN })
                HelpMode.FEEDBACK -> FeedbackForm(onDone = { mode = HelpMode.MAIN })
            }
        }
    }
}

@Composable
private fun HelpMain(
    expandedFaq: Int,
    onFaqClick: (Int) -> Unit,
    onContact: () -> Unit,
    onBug: () -> Unit,
    onFeedback: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PicoGroupCard {
            PicoListRow(PicoIcons.Mail, stringResource(R.string.contact_support), onClick = onContact)
            PicoListRow(PicoIcons.Help, stringResource(R.string.report_a_bug), onClick = onBug)
            PicoListRow(PicoIcons.Edit, stringResource(R.string.send_feedback), onClick = onFeedback, showDivider = false)
        }
        Spacer(Modifier.height(AppDimens.GroupSpacing))
        SectionHeader(stringResource(R.string.faq))
        Spacer(Modifier.height(AppDimens.Space8))
        PicoGroupCard {
            faqs.forEachIndexed { index, faq ->
                FaqRow(
                    faq = faq,
                    expanded = expandedFaq == index,
                    onClick = { onFaqClick(index) },
                    showDivider = index != faqs.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun FaqRow(faq: Faq, expanded: Boolean, onClick: () -> Unit, showDivider: Boolean) {
    Column {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .pressClickable(AppShapes.Card, onClick = onClick)
                .padding(horizontal = AppDimens.SettingsHorizontalPadding, vertical = AppDimens.SettingsVerticalPadding),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(faq.questionRes), style = AppTypography.BodyMedium, modifier = Modifier.weight(1f))
                Icon(painterResource(PicoIcons.Chevron), null, tint = PicoColors.current.TextTertiary)
            }
            if (expanded) {
                Spacer(Modifier.height(AppDimens.Space8))
                Text(stringResource(faq.answerRes), style = AppTypography.Caption, color = PicoColors.current.TextSecondary)
            }
        }
        if (showDivider) Box(Modifier.fillMaxWidth().padding(start = AppDimens.SettingsDividerInset).height(AppDimens.StrokeThin).background(PicoColors.current.Border))
    }
}

/** Shared multiline form styling for bug and feedback. */
@Composable
private fun FormField(value: String, onValue: (String) -> Unit, placeholder: String, minLines: Int) {
    PicoTextField(
        value = value,
        onValueChange = onValue,
        placeholder = placeholder,
        singleLine = false,
        minLines = minLines,
    )
}

@Composable
private fun BugReportForm(onDone: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var description by remember { mutableStateOf("") }
    var screenshot by remember { mutableStateOf<Uri?>(null) }
    var loading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { screenshot = it }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space12),
        ) {
            FormField(description, { description = it }, stringResource(R.string.describe_what_happened), 4)
            if (description.isNotBlank() && description.trim().length < 10) {
                Text(stringResource(R.string.please_add_a_little_more_detail), style = AppTypography.Caption, color = PicoColors.current.Error)
            }
            PicoGroupCard {
                PicoListRow(
                    PicoIcons.Archive,
                    stringResource(if (screenshot == null) R.string.attach_screenshot else R.string.screenshot_attached),
                    onClick = { picker.launch("image/*") },
                    showDivider = false,
                )
            }
            PicoPrimaryButton(
                text = stringResource(if (loading) R.string.sending else R.string.send),
                onClick = {
                    scope.launch {
                        loading = true
                        // Screenshot upload is deferred (server accepts text+device info for beta).
                        val sent = com.askpico.pico.di.AppContainer.instance.bugReports.send(description, "bug")
                        loading = false
                        if (sent) {
                            snackbar.showSnackbar(context.getString(R.string.bug_report_sent))
                            onDone()
                        } else {
                            snackbar.showSnackbar(context.getString(R.string.could_not_send_try_again))
                        }
                    }
                },
                enabled = !loading && description.trim().length >= 10,
            )
        }
        PicoSnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun FeedbackForm(onDone: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var feedback by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space12),
        ) {
            FormField(feedback, { feedback = it }, stringResource(R.string.what_would_you_like_pico_to_improve), 5)
            PicoPrimaryButton(
                text = stringResource(if (loading) R.string.sending else R.string.send),
                onClick = {
                    scope.launch {
                        loading = true
                        val sent = com.askpico.pico.di.AppContainer.instance.bugReports.send(feedback, "feedback")
                        loading = false
                        if (sent) {
                            snackbar.showSnackbar(context.getString(R.string.feedback_sent))
                            onDone()
                        } else {
                            snackbar.showSnackbar(context.getString(R.string.could_not_send_try_again))
                        }
                    }
                },
                enabled = !loading && feedback.trim().length >= 4,
            )
        }
        PicoSnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

private fun openSupport(context: Context) {
    val body = context.getString(R.string.describe_the_problem) + "\n\n\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE}\nApp: 1.0.0-beta.1"
    openMail(context, context.getString(R.string.pico_support_request), body)
}

private fun openMail(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:support@askpico.example")
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No mail client installed.
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun HelpPreview() {
    PicoTheme { HelpSheet(onDismiss = {}) }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800, locale = "ur")
@Composable
private fun HelpRtlPreview() {
    PicoTheme { HelpSheet(onDismiss = {}) }
}
