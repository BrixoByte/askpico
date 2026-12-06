package com.askpico.pico.ui.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes

/** Shared bottom-sheet scaffold used by Settings, Memory and Help. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PicoSheet(onDismiss: () -> Unit, fullHeight: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PicoColors.current.Surface,
        contentColor = PicoColors.current.TextPrimary,
        shape = AppShapes.Sheet,
        scrimColor = PicoColors.current.PopupScrim,
    ) {
        // No close icon: the sheet dismisses by dragging the grabber down (Material3
        // built-in), tapping the scrim, or the system back gesture — the standard sheet
        // interactions users already know.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (fullHeight) Modifier.fillMaxHeight(0.9f) else Modifier)
                .padding(horizontal = AppDimens.ScreenHorizontal)
                .padding(bottom = AppDimens.Space24),
            content = content,
        )
    }
}
