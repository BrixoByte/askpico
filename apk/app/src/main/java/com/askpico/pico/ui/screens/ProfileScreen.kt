package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import android.app.Activity
import com.askpico.pico.data.MockRepository
import com.askpico.pico.data.billing.BillingRepository
import com.askpico.pico.di.AppContainer
import com.askpico.pico.ui.designsystem.MascotAvatar
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.designsystem.PicoGroupCard
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoCard
import com.askpico.pico.ui.designsystem.PicoListRow
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import com.askpico.pico.ui.designsystem.PicoColors

/** Minimal clickable helper kept local to avoid touching the design system. */
private fun Modifier.pressClickableSimple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

/** Profile tab with centered identity, plan chip, and two grouped settings cards. */
@Composable
fun ProfileScreen(onAccountClick: () -> Unit = {}, onHelpClick: () -> Unit = {}, onMemoryClick: () -> Unit = {}) {
    val session by MockRepository.session.collectAsState()
    val billing = remember { AppContainer.instance.billing }
    val billingState by billing.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(billingState.verifiedPlan) {
        if (billingState.verifiedPlan != session.plan) MockRepository.setPlan(billingState.verifiedPlan)
    }
    var plansOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppDimens.ScreenHorizontal)
            .padding(bottom = AppDimens.ScreenBottomClearance),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(AppDimens.Space24))
        MascotAvatar(outerSize = AppDimens.ProfileAvatarOuter, mascotSize = AppDimens.ProfileAvatar)
        Spacer(Modifier.height(AppDimens.Space14))
        Text(text = session.name.ifBlank { stringResource(R.string.guest) }, style = AppTypography.ProfileName, textAlign = TextAlign.Center)
        Spacer(Modifier.height(AppDimens.SectionSpacing))
        PicoGroupCard {
            PicoListRow(PicoIcons.Plan, stringResource(R.string.plan), onClick = { plansOpen = true }, trailing = if (session.plan == com.askpico.pico.data.Plan.GUEST) stringResource(R.string.guest) else session.plan.label)
            PicoListRow(PicoIcons.Settings, stringResource(R.string.settings), onClick = { settingsOpen = true })
            PicoListRow(PicoIcons.Memory, stringResource(R.string.memory), onClick = onMemoryClick)
            PicoListRow(PicoIcons.Help, stringResource(R.string.help_and_bug_report), onClick = onHelpClick, showDivider = false)
        }
        Spacer(Modifier.height(AppDimens.GroupSpacing))
        PicoGroupCard {
            PicoListRow(PicoIcons.PersonOutline, stringResource(R.string.account), onClick = onAccountClick)
            PicoListRow(
                PicoIcons.Logout,
                stringResource(R.string.sign_out),
                onClick = { MockRepository.signOut() },
                destructive = true,
                showDivider = false,
            )
        }
    }

    if (plansOpen) PlansSheet(onDismiss = { plansOpen = false })
    if (settingsOpen) SettingsSheet(onDismiss = { settingsOpen = false })
}

/** Plan choices sheet. Billing behavior is intentionally unchanged. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlansSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val billing = remember { AppContainer.instance.billing }
    val billingState by billing.state.collectAsState()

    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space12),
        ) {
            Text(text = stringResource(R.string.upgrade_your_plan), style = AppTypography.Heading)
            PlanCard(stringResource(R.string.go), stringResource(R.string.pkr_299_week), listOf(stringResource(R.string.smart_daily_allowance), stringResource(R.string.file_uploads)), enabled = !billingState.loading) {
                activity?.let { billing.launchPurchase(it, BillingRepository.PRODUCT_GO) }
            }
            PlanCard(stringResource(R.string.pro), stringResource(R.string.pkr_1_499_month), listOf(stringResource(R.string.more_deep_access), stringResource(R.string.local_payment_methods)), enabled = !billingState.loading) {
                activity?.let { billing.launchPurchase(it, BillingRepository.PRODUCT_PRO) }
            }
            PlanCard(stringResource(R.string.team), stringResource(R.string.coming_soon), emptyList(), enabled = false) { }
            if (billingState.loading) {
                Text(text = stringResource(R.string.verifying_purchase), style = AppTypography.Caption, color = PicoColors.current.TextSecondary)
            }
            if (billingState.error) {
                Text(text = stringResource(R.string.purchase_could_not_verify), style = AppTypography.Caption, color = PicoColors.current.Warning)
            }
            Text(
                text = stringResource(R.string.restore_purchases),
                style = AppTypography.Label,
                color = PicoColors.current.PrimaryOnLight,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressClickableSimple { billing.restorePurchases() }
                    .padding(vertical = AppDimens.Space8),
            )
            Text(text = stringResource(R.string.beta_pricing_subject_to_revision), style = AppTypography.Caption, color = PicoColors.current.TextTertiary)
            Text(text = stringResource(R.string.payments_by_google_play), style = AppTypography.Caption, color = PicoColors.current.TextTertiary)
        }
    }
}

@Composable
private fun PlanCard(title: String, price: String, bullets: List<String>, enabled: Boolean, onChoose: () -> Unit) {
    PicoCard {
        Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Space6)) {
            Text(text = title, style = AppTypography.BodyMedium)
            Text(text = price, style = AppTypography.Label, color = PicoColors.current.TextSecondary)
            bullets.forEach { Text(text = "• $it", style = AppTypography.Caption, color = PicoColors.current.TextSecondary) }
            Spacer(Modifier.height(AppDimens.Space6))
            PicoPrimaryButton(text = if (enabled) stringResource(R.string.choose_plan, title) else stringResource(R.string.coming_soon), onClick = onChoose, enabled = enabled)
        }
    }
}

/** Simple token-styled information sheet used for local Profile destinations. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoSheet(title: String, body: String, onDismiss: () -> Unit) {
    PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(AppDimens.Space14),
        ) {
            Text(text = title, style = AppTypography.Heading)
            Text(text = body, style = AppTypography.Body, color = PicoColors.current.TextSecondary)
        }
    }
}


@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun ProfilePreview360() {
    PicoTheme { ProfileScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Composable
private fun ProfilePreview412() {
    PicoTheme { ProfileScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900, locale = "ur")
@Composable
private fun ProfilePreviewUrdu() {
    PicoTheme { ProfileScreen() }
}
