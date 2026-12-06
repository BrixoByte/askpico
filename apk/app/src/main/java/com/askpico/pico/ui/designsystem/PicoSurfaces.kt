package com.askpico.pico.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.askpico.pico.R
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography

/** Shared rounded content card with the standard border and padding. */
@Composable
fun PicoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val shape = AppShapes.Card
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PicoColors.current.Surface, shape)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, shape)
            .then(if (onClick != null) Modifier.pressClickable(shape, onClick = onClick) else Modifier)
            .padding(AppDimens.CardPadding),
    ) {
        content()
    }
}

/** Standard top bar: circular icon buttons at both ends and a centered title. */
@Composable
fun PicoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    startIcon: Int? = null,
    startDescription: String? = null,
    onStartClick: (() -> Unit)? = null,
    endIcon: Int? = null,
    endDescription: String? = null,
    onEndClick: (() -> Unit)? = null,
) {
    Box(modifier = modifier.fillMaxWidth().heightIn(min = AppDimens.CircleButton)) {
        Row(modifier = Modifier.align(Alignment.CenterStart)) {
            if (startIcon != null && startDescription != null && onStartClick != null) {
                PicoIconButton(startIcon, startDescription, onStartClick)
            }
        }
        Text(
            text = title,
            style = AppTypography.Heading,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = AppDimens.CircleButton + AppDimens.Space8),
        )
        Row(modifier = Modifier.align(Alignment.CenterEnd)) {
            if (endIcon != null && endDescription != null && onEndClick != null) {
                PicoIconButton(endIcon, endDescription, onEndClick)
            }
        }
    }
}

/** Dialog header with the standard circular close action. */
@Composable
fun PicoDialogTitle(title: String, onDismiss: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = AppTypography.Heading,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        PicoIconButton(PicoIcons.Close, stringResource(R.string.close), onClick = onDismiss)
    }
}

/** Token-styled decision dialog; destructive confirmation is explicit text by design. */
@Composable
fun PicoDialog(
    title: String,
    body: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PicoColors.current.Surface,
        titleContentColor = PicoColors.current.TextPrimary,
        textContentColor = PicoColors.current.TextSecondary,
        shape = AppShapes.Card,
        title = { PicoDialogTitle(title, onDismiss) },
        text = { Text(body, style = AppTypography.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, style = AppTypography.Label, color = if (destructive) PicoColors.current.Error else PicoColors.current.PrimaryOnLight)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), style = AppTypography.Label, color = PicoColors.current.TextPrimary)
            }
        },
    )
}

/** Shared dark/light-aware snackbar host used by sheets. */
@Composable
fun PicoSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppDimens.ScreenHorizontal, vertical = AppDimens.Space8)
                .clip(AppShapes.Field)
                .background(PicoColors.current.SurfaceHigh, AppShapes.Field)
                .border(AppDimens.StrokeThin, PicoColors.current.Border, AppShapes.Field)
                .padding(horizontal = AppDimens.Space16, vertical = AppDimens.Space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(data.visuals.message, style = AppTypography.Label, color = PicoColors.current.TextPrimary, modifier = Modifier.weight(1f))
            data.visuals.actionLabel?.let { action ->
                TextButton(onClick = { data.performAction() }) {
                    Text(action, style = AppTypography.Label, color = PicoColors.current.PrimaryOnLight)
                }
            }
        }
    }
}

/** Shared empty-state block with mascot-sized slot optional. */
@Composable
fun PicoEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    visual: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(AppDimens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        visual?.invoke()
        if (visual != null) Spacer(Modifier.height(AppDimens.Space16))
        Text(title, style = AppTypography.Heading, textAlign = TextAlign.Center)
        Spacer(Modifier.height(AppDimens.Space8))
        Text(body, style = AppTypography.Body, color = PicoColors.current.TextSecondary, textAlign = TextAlign.Center)
    }
}

/** Rectangular loading skeleton block. */
@Composable
fun PicoSkeleton(height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(AppShapes.Card)
            .background(PicoColors.current.SurfaceHigh),
    )
}

/** Small circular count/status badge. */
@Composable
fun PicoBadge(text: String, modifier: Modifier = Modifier, color: Color = PicoColors.current.Badge) {
    Box(
        modifier = modifier.sizeIn(minWidth = AppDimens.BottomBarBadge, minHeight = AppDimens.BottomBarBadge).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppTypography.Caption.copy(fontSize = 10.sp, lineHeight = 10.sp), color = PicoColors.current.OnBadge)
    }
}
