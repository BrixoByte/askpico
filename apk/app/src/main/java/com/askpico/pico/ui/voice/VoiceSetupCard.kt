package com.askpico.pico.ui.voice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.askpico.pico.R
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.PicoSecondaryButton
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.designsystem.PicoColors

/**
 * Voice setup card (spec 5.6): shown when the speak language's offline voice data is missing.
 * Download opens the system TTS installer; Try again re-checks; Later keeps the app in text mode.
 */
@Composable
fun VoiceSetupSheet(
    urdu: Boolean,
    onDownload: () -> Unit,
    onTryAgain: () -> Unit,
    onLater: () -> Unit,
    onDismiss: () -> Unit,
) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(AppDimens.Space8))
            Text(
                text = stringResource(if (urdu) R.string.voice_setup_title_urdu else R.string.voice_setup_title),
                style = AppTypography.Heading,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppDimens.Space10))
            Text(
                text = stringResource(R.string.voice_setup_body),
                style = AppTypography.Body,
                color = PicoColors.current.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppDimens.Space22))
            PicoPrimaryButton(text = stringResource(R.string.download), onClick = onDownload)
            Spacer(Modifier.height(AppDimens.Space10))
            PicoSecondaryButton(text = stringResource(R.string.try_again), onClick = onTryAgain)
            Spacer(Modifier.height(AppDimens.Space10))
            PicoSecondaryButton(text = stringResource(R.string.later), onClick = {
                onLater()
                onDismiss()
            })
            Spacer(Modifier.height(AppDimens.Space16))
        }
    }
}
