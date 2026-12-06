package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import com.askpico.pico.BuildConfig
import com.askpico.pico.di.AppContainer
import com.askpico.pico.data.LocalMemoryRepository
import com.askpico.pico.data.MockRepository
import com.askpico.pico.ui.designsystem.PicoIconButton
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoTextField
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.SectionHeader
import com.askpico.pico.ui.designsystem.PicoGroupCard
import com.askpico.pico.ui.designsystem.PicoListRow
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.picoSettingsRowMinHeight
import com.askpico.pico.ui.theme.PicoTheme
import kotlinx.coroutines.launch
import com.askpico.pico.ui.designsystem.PicoColors
import com.askpico.pico.ui.designsystem.PicoSnackbarHost
import com.askpico.pico.ui.designsystem.PicoDialog
import com.askpico.pico.ui.designsystem.PicoDialogTitle
import com.askpico.pico.ui.designsystem.PicoSheet

private enum class AccountSheet { NAME, EMAIL, PASSWORD }
private enum class AccountDialog { CLEAR_CHATS, DELETE_MEMORY, DELETE_ACCOUNT, DELETE_CONFIRM }

/** Rebuilt account screen with security, data, about and danger-zone actions. */
@Composable
fun AccountScreen(onBack: () -> Unit = {}, onReplaySplash: () -> Unit = {}) {
    val session by MockRepository.session.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val repository = remember { AppContainer.instance.accountRepository }
    var sheet by remember { mutableStateOf<AccountSheet?>(null) }
    var dialog by remember { mutableStateOf<AccountDialog?>(null) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }
    var working by remember { mutableStateOf(false) }
    val guest = !session.isSignedIn

    Box(modifier = Modifier.fillMaxSize().background(PicoColors.current.Background)) {
        if (info != null) {
            StaticInfoScreen(title = info!!.first, body = info!!.second, onBack = { info = null })
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppDimens.ScreenHorizontal)
                    .padding(bottom = AppDimens.ScreenBottomClearance),
            ) {
                Spacer(Modifier.height(AppDimens.ScreenVertical))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PicoIconButton(PicoIcons.Back, stringResource(R.string.back), onClick = onBack)
                    Spacer(Modifier.width(AppDimens.Space14))
                    Text(text = stringResource(R.string.account), style = AppTypography.Heading)
                }
                Spacer(Modifier.height(AppDimens.Space20))

                SectionHeader(stringResource(R.string.profile))
                Spacer(Modifier.height(AppDimens.Space8))
                PicoGroupCard {
                    PicoListRow(PicoIcons.PersonOutline, stringResource(R.string.name), onClick = { sheet = AccountSheet.NAME }, trailing = session.name.ifBlank { stringResource(R.string.guest) })
                    PlainRow(PicoIcons.Mail, stringResource(R.string.email), session.email.ifBlank { stringResource(R.string.guest_account) }, showDivider = false)
                }

                Spacer(Modifier.height(AppDimens.GroupSpacing))
                SectionHeader(stringResource(R.string.security))
                Spacer(Modifier.height(AppDimens.Space8))
                PicoGroupCard {
                    SecurityRow(stringResource(R.string.change_email), guest) { sheet = AccountSheet.EMAIL }
                    SecurityRow(stringResource(R.string.change_password), guest, showDivider = false) { sheet = AccountSheet.PASSWORD }
                }

                Spacer(Modifier.height(AppDimens.GroupSpacing))
                SectionHeader(stringResource(R.string.data))
                Spacer(Modifier.height(AppDimens.Space8))
                PicoGroupCard {
                    PicoListRow(PicoIcons.Delete, stringResource(R.string.clear_chat_history), onClick = { dialog = AccountDialog.CLEAR_CHATS }, destructive = true)
                    PicoListRow(PicoIcons.Memory, stringResource(R.string.delete_memory), onClick = { dialog = AccountDialog.DELETE_MEMORY }, destructive = true, showDivider = false)
                }

                Spacer(Modifier.height(AppDimens.GroupSpacing))
                SectionHeader(stringResource(R.string.about))
                Spacer(Modifier.height(AppDimens.Space8))
                PicoGroupCard {
                    PicoListRow(
                        PicoIcons.Sparkle,
                        stringResource(R.string.app_version),
                        onClick = {
                            info = context.getString(R.string.app_version) to context.getString(R.string.pico_1_0_0_beta_1_local_beta_build_using_sam)
                        },
                        onLongClick = if (BuildConfig.DEBUG) onReplaySplash else null,
                    )
                    PicoListRow(PicoIcons.Lock, stringResource(R.string.privacy_policy), onClick = { legalDocument = LegalDocument.PRIVACY })
                    PicoListRow(PicoIcons.Help, stringResource(R.string.terms_of_service), onClick = { legalDocument = LegalDocument.TERMS })
                    PicoListRow(PicoIcons.Plan, stringResource(R.string.rate_the_app), onClick = { openStore(context) }, showDivider = false)
                }

                Spacer(Modifier.height(AppDimens.GroupSpacing))
                SectionHeader(stringResource(R.string.danger_zone))
                Spacer(Modifier.height(AppDimens.Space8))
                PicoGroupCard {
                    PicoListRow(PicoIcons.Delete, stringResource(R.string.delete_account), onClick = { dialog = AccountDialog.DELETE_ACCOUNT }, destructive = true, showDivider = false)
                }
            }
        }
        PicoSnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    when (sheet) {
        AccountSheet.NAME -> NameSheet(
            initial = session.name,
            onDismiss = { sheet = null },
            onSave = { name ->
                scope.launch {
                    working = true
                    repository.updateName(name)
                    MockRepository.updateName(name)
                    working = false
                    sheet = null
                    snackbar.showSnackbar(context.getString(R.string.name_updated))
                }
            },
            loading = working,
        )
        AccountSheet.EMAIL -> EmailSheet(
            loading = working,
            onDismiss = { sheet = null },
            onSave = { email, password ->
                scope.launch {
                    working = true
                    repository.changeEmail(email, password)
                    MockRepository.updateEmail(email)
                    working = false
                    sheet = null
                    snackbar.showSnackbar(context.getString(R.string.email_updated))
                }
            },
        )
        AccountSheet.PASSWORD -> PasswordSheet(
            loading = working,
            onDismiss = { sheet = null },
            onSave = { current, new ->
                scope.launch {
                    working = true
                    repository.changePassword(current, new)
                    working = false
                    sheet = null
                    snackbar.showSnackbar(context.getString(R.string.password_updated))
                }
            },
        )
        null -> Unit
    }

    when (dialog) {
        AccountDialog.CLEAR_CHATS -> PicoConfirmDialog(
            title = stringResource(R.string.clear_chat_history_21b27),
            body = stringResource(R.string.all_locally_stored_conversations_will_be_rem),
            confirm = stringResource(R.string.clear),
            onConfirm = {
                MockRepository.clearConversations()
                dialog = null
                scope.launch { snackbar.showSnackbar(context.getString(R.string.chat_history_cleared)) }
            },
            onDismiss = { dialog = null },
        )
        AccountDialog.DELETE_MEMORY -> PicoConfirmDialog(
            title = stringResource(R.string.delete_memory_c8484),
            body = stringResource(R.string.pico_will_forget_everything_saved_in_memory),
            confirm = stringResource(R.string.delete),
            onConfirm = {
                com.askpico.pico.di.AppContainer.instance.memoryRepository.clear()
                dialog = null
                scope.launch { snackbar.showSnackbar(context.getString(R.string.memory_deleted)) }
            },
            onDismiss = { dialog = null },
        )
        AccountDialog.DELETE_ACCOUNT -> PicoConfirmDialog(
            title = stringResource(R.string.delete_account_f5842),
            body = stringResource(R.string.this_permanently_removes_the_account_and_loc),
            confirm = stringResource(R.string.action_continue),
            onConfirm = { dialog = AccountDialog.DELETE_CONFIRM },
            onDismiss = { dialog = null },
        )
        AccountDialog.DELETE_CONFIRM -> DeleteConfirmDialog(
            loading = working,
            onDelete = {
                scope.launch {
                    working = true
                    repository.deleteAccount()
                    MockRepository.signOut()
                    working = false
                }
            },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }

    legalDocument?.let { document ->
        LegalSheet(document = document, onDismiss = { legalDocument = null })
    }
}

@Composable
private fun PlainRow(icon: Int, label: String, value: String, showDivider: Boolean) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = picoSettingsRowMinHeight()).padding(horizontal = AppDimens.SettingsHorizontalPadding), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = PicoColors.current.TextPrimary, modifier = Modifier.size(AppDimens.SettingsIcon))
        Spacer(Modifier.width(AppDimens.Space16))
        Text(label, style = AppTypography.Body, modifier = Modifier.weight(1f))
        Text(value, style = AppTypography.Label, color = PicoColors.current.TextSecondary)
    }
}

@Composable
private fun SecurityRow(label: String, disabled: Boolean, showDivider: Boolean = true, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = picoSettingsRowMinHeight())
                .pressClickable(AppShapes.Card) { if (disabled) MockRepository.signOut() else onClick() }
                .padding(horizontal = AppDimens.SettingsHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(PicoIcons.Lock), null, tint = if (disabled) PicoColors.current.TextTertiary else PicoColors.current.TextPrimary, modifier = Modifier.size(AppDimens.SettingsIcon))
            Spacer(Modifier.width(AppDimens.Space16))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = AppTypography.Body, color = if (disabled) PicoColors.current.TextTertiary else PicoColors.current.TextPrimary)
                if (disabled) Text(stringResource(R.string.sign_in_to_use), style = AppTypography.Caption, color = PicoColors.current.TextTertiary)
            }
            Icon(painterResource(PicoIcons.Chevron), null, tint = PicoColors.current.TextTertiary, modifier = Modifier.size(AppDimens.SettingsChevron))
        }
        if (showDivider) Box(Modifier.fillMaxWidth().padding(start = AppDimens.SettingsDividerInset).height(AppDimens.StrokeThin).background(PicoColors.current.Border))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetShell(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppDimens.Space12)) {
            Text(title, style = AppTypography.Heading)
            content()
        }
    }
}

@Composable
private fun ErrorLine(text: String?) {
    if (text != null) Text(text, style = AppTypography.Caption, color = PicoColors.current.Error)
}

@Composable
private fun NameSheet(initial: String, loading: Boolean, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val error = value.isNotBlank() && value.trim().length < 2
    SheetShell(stringResource(R.string.edit_name), onDismiss) {
        PicoTextField(value, { value = it }, stringResource(R.string.name))
        ErrorLine(if (error) stringResource(R.string.name_must_be_at_least_2_characters) else null)
        PicoPrimaryButton(if (loading) stringResource(R.string.saving) else stringResource(R.string.save), { if (value.trim().length >= 2) onSave(value.trim()) }, enabled = !loading && value.trim().length >= 2)
    }
}

@Composable
private fun EmailSheet(loading: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val emailValid = android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    SheetShell(stringResource(R.string.change_email), onDismiss) {
        PicoTextField(email, { email = it }, stringResource(R.string.new_email), leadingIcon = PicoIcons.Mail)
        ErrorLine(if (email.isNotEmpty() && !emailValid) stringResource(R.string.enter_a_valid_email) else null)
        PicoTextField(password, { password = it }, stringResource(R.string.current_password), leadingIcon = PicoIcons.Lock, visualTransformation = PasswordVisualTransformation())
        ErrorLine(if (password.isEmpty()) stringResource(R.string.enter_your_current_password) else null)
        PicoPrimaryButton(if (loading) stringResource(R.string.saving) else stringResource(R.string.save), { onSave(email.trim(), password) }, enabled = !loading && emailValid && password.isNotEmpty())
    }
}

@Composable
private fun PasswordSheet(loading: Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    val valid = current.isNotEmpty() && new.length >= 8 && new != current && confirm == new
    SheetShell(stringResource(R.string.change_password), onDismiss) {
        PasswordField(current, { current = it }, stringResource(R.string.current_password), showCurrent) { showCurrent = !showCurrent }
        PasswordField(new, { new = it }, stringResource(R.string.new_password), showNew) { showNew = !showNew }
        ErrorLine(if (new.isNotEmpty() && new.length < 8) stringResource(R.string.use_at_least_8_characters) else if (new.isNotEmpty() && new == current) stringResource(R.string.new_password_must_be_different) else null)
        PasswordField(confirm, { confirm = it }, stringResource(R.string.confirm_new_password), showConfirm) { showConfirm = !showConfirm }
        ErrorLine(if (confirm.isNotEmpty() && confirm != new) stringResource(R.string.passwords_do_not_match) else null)
        PicoPrimaryButton(if (loading) stringResource(R.string.saving) else stringResource(R.string.save), { onSave(current, new) }, enabled = !loading && valid)
    }
}

@Composable
private fun PasswordField(value: String, onValue: (String) -> Unit, label: String, visible: Boolean, onToggle: () -> Unit) {
    PicoTextField(
        value = value,
        onValueChange = onValue,
        placeholder = label,
        leadingIcon = PicoIcons.Lock,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Icon(
                painterResource(if (visible) PicoIcons.VisibilityOff else PicoIcons.Visibility),
                contentDescription = if (visible) stringResource(R.string.hide_password) else stringResource(R.string.show_password),
                tint = PicoColors.current.TextSecondary,
                modifier = Modifier.size(AppDimens.Icon).clip(CircleShape).pressClickable(CircleShape, onClick = onToggle),
            )
        },
    )
}

@Composable
fun PicoConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    PicoDialog(title = title, body = body, confirm = confirm, onConfirm = onConfirm, onDismiss = onDismiss, destructive = true)
}

@Composable
private fun DeleteConfirmDialog(loading: Boolean, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PicoColors.current.Surface,
        title = { PicoDialogTitle(stringResource(R.string.type_delete_to_confirm), onDismiss) },
        text = {
            Column {
                Text(stringResource(R.string.this_action_cannot_be_undone), style = AppTypography.Body, color = PicoColors.current.TextSecondary)
                Spacer(Modifier.height(AppDimens.Space12))
                PicoTextField(value, { value = it }, stringResource(R.string.delete_d6f56))
            }
        },
        confirmButton = { TextButton(onClick = onDelete, enabled = value == stringResource(R.string.delete_d6f56) && !loading) { Text(if (loading) stringResource(R.string.deleting) else stringResource(R.string.delete), style = AppTypography.Label, color = PicoColors.current.Error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = AppTypography.Label, color = PicoColors.current.TextPrimary) } },
    )
}

@Composable
private fun StaticInfoScreen(title: String, body: String, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = AppDimens.ScreenHorizontal)) {
        Spacer(Modifier.height(AppDimens.ScreenVertical))
        Row(verticalAlignment = Alignment.CenterVertically) {
            PicoIconButton(PicoIcons.Back, stringResource(R.string.back), onClick = onBack)
            Spacer(Modifier.width(AppDimens.Space14))
            Text(title, style = AppTypography.Heading)
        }
        Spacer(Modifier.height(AppDimens.Space24))
        Text(body, style = AppTypography.Body, color = PicoColors.current.TextSecondary)
    }

}

private fun openStore(context: android.content.Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=" + context.packageName)))
    } catch (_: ActivityNotFoundException) {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=" + context.packageName)))
    }
}


@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun AccountPreview() {
    PicoTheme { AccountScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800, locale = "ur")
@Composable
private fun AccountRtlPreview() {
    PicoTheme { AccountScreen() }
}
