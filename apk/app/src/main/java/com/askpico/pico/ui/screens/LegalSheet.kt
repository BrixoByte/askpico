package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import com.askpico.pico.R
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoPrimaryButton
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import com.askpico.pico.ui.designsystem.PicoColors

enum class LegalDocument { PRIVACY, TERMS }

private data class LegalSection(val title: String, val body: String)

@Composable
fun LegalSheet(document: LegalDocument, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val title = stringResource(if (document == LegalDocument.PRIVACY) R.string.privacy_policy else R.string.terms_of_service)
    val updated = remember(locale) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(LocalDate.of(2025, 1, 15))
    }
    // TODO(legal): replace the placeholder raw legal text with final reviewed legal copy before release.
    val raw = remember(document, locale) {
        val res = if (document == LegalDocument.PRIVACY) R.raw.privacy_policy else R.raw.terms_of_service
        context.resources.openRawResource(res).bufferedReader().use { it.readText() }
    }
    val sections = remember(raw) { parseLegalSections(raw) }

    PicoSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(title, style = AppTypography.Title)
            Spacer(Modifier.height(AppDimens.Space4))
            Text(
                stringResource(R.string.last_updated, updated),
                style = AppTypography.Caption,
                color = PicoColors.current.TextSecondary,
            )
            Spacer(Modifier.height(AppDimens.Space16))
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppDimens.Space18),
            ) {
                items(sections.size) { index ->
                    val section = sections[index]
                    Column {
                        Text(
                            text = "${index + 1}. ${section.title}",
                            style = AppTypography.Body.copy(fontWeight = FontWeight.SemiBold),
                            color = PicoColors.current.TextPrimary,
                        )
                        Spacer(Modifier.height(AppDimens.Space6))
                        Text(
                            text = section.body,
                            style = AppTypography.Body.copy(textDirection = TextDirection.Content),
                            color = PicoColors.current.TextSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(AppDimens.Space16))
            PicoPrimaryButton(
                text = stringResource(R.string.close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            )
        }
    }
}

private fun parseLegalSections(raw: String): List<LegalSection> {
    val sections = mutableListOf<LegalSection>()
    var title: String? = null
    val body = StringBuilder()
    fun flush() {
        val current = title ?: return
        sections.add(LegalSection(current, body.toString().trim()))
        body.clear()
    }
    raw.lines().forEach { line ->
        if (line.startsWith("# ")) {
            flush()
            title = line.removePrefix("# ").trim()
        } else {
            body.appendLine(line)
        }
    }
    flush()
    return sections
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Composable
private fun PrivacySheetPreview() {
    PicoTheme { LegalSheet(LegalDocument.PRIVACY, onDismiss = {}) }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Composable
private fun TermsRtlPreview() {
    PicoTheme { LegalSheet(LegalDocument.TERMS, onDismiss = {}) }
}
