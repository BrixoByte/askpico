package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.askpico.pico.BuildConfig
import androidx.lifecycle.viewmodel.compose.viewModel
import com.askpico.pico.data.AuthError
import com.askpico.pico.data.MockRepository
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.designsystem.PicoAutoSizeText
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoTextField
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.PicoSecondaryButton
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import com.askpico.pico.ui.designsystem.PicoColors

/** Authentication screen using the same dark inputs, pill buttons, and token system as the rest of the app. */
@Composable
fun AuthScreen() {
    val viewModel: AuthViewModel = viewModel()
    val authState by viewModel.state.collectAsState()
    var twoFactorCode by remember { mutableStateOf("") }
    var signUp by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var resetPassword by remember { mutableStateOf(false) }
    var legalDocument by remember { mutableStateOf<LegalDocument?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppDimens.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppDimens.Space14),
    ) {
        Spacer(Modifier.height(AppDimens.Space16))
        Mascot(size = AppDimens.OnboardingMascot)
        Text(text = stringResource(R.string.app_name), style = AppTypography.Title)

        Surface(shape = AppShapes.Pill, color = PicoColors.current.Surface) {
            Row(modifier = Modifier.padding(AppDimens.Space4)) {
                SegmentButton(stringResource(R.string.sign_in), selected = !signUp, modifier = Modifier.weight(1f)) {
                    signUp = false
                    message = null
                }
                SegmentButton(stringResource(R.string.sign_up), selected = signUp, modifier = Modifier.weight(1f)) {
                    signUp = true
                    message = null
                }
            }
        }

        if (signUp) {
            PicoTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = stringResource(R.string.name),
                leadingIcon = PicoIcons.PersonOutline,
            )
        }
        PicoTextField(
            value = email,
            onValueChange = { email = it },
            placeholder = stringResource(R.string.email),
            leadingIcon = PicoIcons.Mail,
        )
        PicoTextField(
            value = password,
            onValueChange = { password = it },
            placeholder = stringResource(R.string.password),
            leadingIcon = PicoIcons.Lock,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                Icon(
                    painterResource(if (passwordVisible) PicoIcons.VisibilityOff else PicoIcons.Visibility),
                    contentDescription = if (passwordVisible) stringResource(R.string.hide_password) else stringResource(R.string.show_password),
                    tint = PicoColors.current.TextSecondary,
                    modifier = Modifier.pressClickable(androidx.compose.foundation.shape.CircleShape) { passwordVisible = !passwordVisible },
                )
            },
        )

        if (!signUp) {
            Text(
                text = stringResource(R.string.forgot_password),
                style = AppTypography.Label,
                color = PicoColors.current.PrimaryOnLight,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressClickable(AppShapes.Pill) { resetPassword = true }
                    .padding(vertical = AppDimens.Space4),
            )
        }

        val errorText = when (authState.error) {
            AuthError.INVALID_CREDENTIALS -> stringResource(R.string.error_invalid_credentials)
            AuthError.EMAIL_IN_USE -> stringResource(R.string.error_email_in_use)
            AuthError.WEAK_PASSWORD -> stringResource(R.string.error_weak_password)
            AuthError.NETWORK -> stringResource(R.string.check_your_connection_and_try_again)
            AuthError.SERVER -> stringResource(R.string.error_server)
            AuthError.UNKNOWN -> stringResource(R.string.error_server)
            null -> null
        }
        errorText?.let {
            Text(text = it, style = AppTypography.Caption, color = PicoColors.current.Warning, textAlign = TextAlign.Center)
        }

        if (authState.twoFactorStep) {
            PicoTextField(
                value = twoFactorCode,
                onValueChange = { twoFactorCode = it },
                placeholder = stringResource(R.string.two_factor_code),
                leadingIcon = PicoIcons.Lock,
            )
            PicoPrimaryButton(
                text = stringResource(R.string.verify),
                enabled = !authState.busy,
                onClick = { viewModel.verifyTwoFactor(twoFactorCode) },
            )
        } else {
            PicoPrimaryButton(
                text = if (signUp) stringResource(R.string.create_account) else stringResource(R.string.sign_in),
                enabled = !authState.busy,
                onClick = {
                    if (signUp) viewModel.signUp(name, email, password) else viewModel.signIn(email, password)
                },
            )
        }

        if (signUp) {
            Text(
                text = stringResource(R.string.by_creating_an_account_you_agree_to_the_priv),
                style = AppTypography.Caption,
                color = PicoColors.current.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }

        PicoSecondaryButton(text = stringResource(R.string.continue_as_guest), onClick = { MockRepository.continueAsGuest() })

        if (BuildConfig.TEST_LOGIN) {
            Text(
                text = stringResource(R.string.test_login_debug_only),
                style = AppTypography.Label,
                color = PicoColors.current.TextSecondary,
                modifier = Modifier
                    .pressClickable(AppShapes.Pill) { MockRepository.testLogin() }
                    .padding(vertical = AppDimens.Space8),
            )
        }

        Spacer(Modifier.height(AppDimens.Space8))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Space16)) {
            Text(stringResource(R.string.privacy), style = AppTypography.Caption, color = PicoColors.current.TextSecondary, modifier = Modifier.pressClickable(AppShapes.Pill) { legalDocument = LegalDocument.PRIVACY })
            Text("|", style = AppTypography.Caption, color = PicoColors.current.TextTertiary)
            Text(stringResource(R.string.terms), style = AppTypography.Caption, color = PicoColors.current.TextSecondary, modifier = Modifier.pressClickable(AppShapes.Pill) { legalDocument = LegalDocument.TERMS })
        }
        Spacer(Modifier.height(AppDimens.Space24))
    }

    if (resetPassword) {
        PasswordResetSheet(initialEmail = email, onDismiss = { resetPassword = false })
    }
    legalDocument?.let { document ->
        LegalSheet(document = document, onDismiss = { legalDocument = null })
    }
}

@Composable
private fun SegmentButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = AppShapes.Pill,
        color = if (selected) PicoColors.current.SurfaceHigh else PicoColors.current.Surface,
        modifier = modifier.pressClickable(AppShapes.Pill, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = AppDimens.SegmentMinHeight).padding(vertical = AppDimens.Space10),
            contentAlignment = Alignment.Center,
        ) {
            PicoAutoSizeText(
                text = label,
                style = AppTypography.Label,
                color = if (selected) PicoColors.current.TextPrimary else PicoColors.current.TextSecondary,
            )
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun AuthPreview360() {
    PicoTheme { AuthScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Composable
private fun AuthPreview412() {
    PicoTheme { AuthScreen() }
}
