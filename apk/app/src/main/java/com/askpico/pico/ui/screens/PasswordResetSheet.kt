package com.askpico.pico.ui.screens
import android.content.res.Configuration

import android.util.Patterns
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.askpico.pico.R
import com.askpico.pico.data.LocalAuthRepository
import com.askpico.pico.di.AppContainer
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoTextField
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.askpico.pico.ui.designsystem.PicoColors

private enum class ResetStep { INPUT, SUCCESS }

@Composable
fun PasswordResetSheet(initialEmail: String, onDismiss: () -> Unit) {
    val repository = remember { AppContainer.instance.authRepository }
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var step by remember { mutableStateOf(ResetStep.INPUT) }
    var email by remember { mutableStateOf(initialEmail) }
    var invalid by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var cooldown by remember { mutableIntStateOf(60) }

    LaunchedEffect(step) {
        if (step == ResetStep.INPUT) focusRequester.requestFocus()
    }
    LaunchedEffect(step) {
        if (step == ResetStep.SUCCESS) {
            cooldown = 60
            while (cooldown > 0) {
                delay(1000)
                cooldown--
            }
        }
    }

    fun send() {
        invalid = !Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
        failed = false
        if (invalid || loading) return
        loading = true
        scope.launch {
            repository.sendPasswordReset(email.trim())
                .onSuccess {
                    loading = false
                    step = ResetStep.SUCCESS
                }
                .onFailure {
                    loading = false
                    failed = true
                }
        }
    }

    PicoSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (slideInHorizontally { it / 3 } + fadeIn()).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut())
                },
                label = "passwordResetStep",
            ) { target ->
                when (target) {
                    ResetStep.INPUT -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(AppDimens.Space16)) {
                        Spacer(Modifier.height(AppDimens.Space8))
                        Text(stringResource(R.string.reset_password), style = AppTypography.Title, textAlign = TextAlign.Center)
                        Text(
                            stringResource(R.string.reset_password_subtitle),
                            style = AppTypography.Body,
                            color = PicoColors.current.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Column {
                            PicoTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    invalid = false
                                    failed = false
                                },
                                placeholder = stringResource(R.string.email),
                                leadingIcon = PicoIcons.Mail,
                                isError = invalid || failed,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { send() }),
                                modifier = Modifier.focusRequester(focusRequester),
                            )
                            if (invalid || failed) {
                                Text(
                                    stringResource(if (invalid) R.string.enter_a_valid_email else R.string.password_reset_error),
                                    style = AppTypography.Caption,
                                    color = PicoColors.current.Error,
                                    modifier = Modifier.padding(top = AppDimens.Space6),
                                )
                            }
                        }
                        PicoPrimaryButton(
                            text = if (loading) stringResource(R.string.sending) else stringResource(R.string.send_reset_link),
                            onClick = ::send,
                            enabled = !loading,
                        )
                    }
                    ResetStep.SUCCESS -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(AppDimens.Space16)) {
                        Spacer(Modifier.height(AppDimens.Space24))
                        Box(
                            modifier = Modifier
                                .size(AppDimens.OnboardingMascot)
                                .background(PicoColors.current.PrimarySoft, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(PicoIcons.Mail), contentDescription = null, tint = PicoColors.current.PrimaryOnLight, modifier = Modifier.size(AppDimens.Icon))
                        }
                        Text(stringResource(R.string.check_your_email), style = AppTypography.Title, textAlign = TextAlign.Center)
                        Text(
                            stringResource(R.string.reset_link_sent_to, email.trim()),
                            style = AppTypography.Body,
                            color = PicoColors.current.TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(AppDimens.Space8))
                        PicoPrimaryButton(text = stringResource(R.string.back_to_sign_in), onClick = onDismiss)
                        TextButton(
                            onClick = {
                                scope.launch {
                                    cooldown = 60
                                    repository.sendPasswordReset(email.trim())
                                    // TODO(backend): surface real resend failures.
                                }
                            },
                            enabled = cooldown == 0,
                        ) {
                            Text(
                                if (cooldown == 0) stringResource(R.string.resend) else stringResource(R.string.resend_in_seconds, cooldown),
                                style = AppTypography.Label,
                                color = if (cooldown == 0) PicoColors.current.PrimaryOnLight else PicoColors.current.TextTertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A)
@Composable
private fun PasswordResetPreview() {
    PicoTheme { PasswordResetSheet(initialEmail = "ali@example.com", onDismiss = {}) }
}
