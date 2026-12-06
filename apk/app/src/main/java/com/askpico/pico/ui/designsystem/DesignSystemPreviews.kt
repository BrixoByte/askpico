package com.askpico.pico.ui.designsystem

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.askpico.pico.data.AppThemeOption
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.PicoTheme

@Composable
private fun ComponentGallery() {
    val text = remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PicoColors.current.Background)
            .padding(AppDimens.Space16),
        verticalArrangement = Arrangement.spacedBy(AppDimens.Space12),
    ) {
        PicoTopBar(
            title = "Settings",
            startIcon = PicoIcons.Back,
            startDescription = "Back",
            onStartClick = {},
            endIcon = PicoIcons.Close,
            endDescription = "Close",
            onEndClick = {},
        )
        PicoTextField(text.value, { text.value = it }, "Your name")
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Space8)) {
            PicoPrimaryButton("Save", onClick = {}, modifier = Modifier.weight(1f))
            PicoSecondaryButton("Cancel", onClick = {}, modifier = Modifier.weight(1f))
        }
        PicoGroupCard {
            PicoListRow(PicoIcons.Notifications, "Notification access", onClick = {}, trailing = "On")
            PicoListRow(PicoIcons.DarkMode, "Theme", onClick = {}, trailing = "System", showDivider = false)
        }
        PicoSelectableCard(selected = true, onClick = {}) {
            PicoAutoSizeText("Selectable card", style = com.askpico.pico.ui.theme.AppTypography.BodyMedium)
        }
        PicoDotsIndicator(count = 6, current = 2)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun ComponentGalleryLightPreview() {
    PicoTheme(themeMode = AppThemeOption.LIGHT) { ComponentGallery() }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 720, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ComponentGalleryDarkPreview() {
    PicoTheme(themeMode = AppThemeOption.DARK) { ComponentGallery() }
}
