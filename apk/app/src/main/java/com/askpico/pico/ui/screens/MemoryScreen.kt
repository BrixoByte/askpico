package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.askpico.pico.data.MemoryItem
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.designsystem.PicoSecondaryButton
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import kotlinx.coroutines.launch
import com.askpico.pico.ui.designsystem.PicoColors
import com.askpico.pico.ui.designsystem.PicoSnackbarHost

/** Memory bottom sheet opened from Profile. Uses the shared fake repository until sync exists. */
@Composable
fun MemorySheet(onDismiss: () -> Unit) {
    val viewModel = rememberMemoryViewModel()
    val memories by viewModel.memories.collectAsState()
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    PicoSheet(onDismiss = onDismiss) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(text = stringResource(R.string.memory), style = AppTypography.Heading)
                Text(text = stringResource(R.string.things_pico_remembers_about_you), style = AppTypography.Caption, color = PicoColors.current.TextSecondary)
                Spacer(Modifier.height(AppDimens.Space20))
                when {
                    state.loading -> MemorySkeleton()
                    state.error -> MemoryError(onRetry = viewModel::refresh)
                    memories.isEmpty() -> MemoryEmpty()
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(AppDimens.Space12)) {
                        items(memories, key = { it.id }) { memory ->
                            MemoryCard(memory = memory, onDelete = {
                                val deleted = viewModel.delete(memory.id)
                                if (deleted != null) {
                                    scope.launch {
                                        val result = snackbar.showSnackbar(context.getString(R.string.memory_deleted), actionLabel = context.getString(R.string.undo))
                                        if (result == SnackbarResult.ActionPerformed) viewModel.restore(deleted)
                                    }
                                }
                            })
                        }
                        item { Spacer(Modifier.height(AppDimens.Space24)) }
                    }
                }
            }
            PicoSnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun MemoryCard(memory: MemoryItem, onDelete: () -> Unit) {
    var expanded by remember(memory.id) { mutableStateOf(false) }
    val shape = AppShapes.ChatCard
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PicoColors.current.Surface, shape)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, shape)
            .pressClickable(shape) { expanded = !expanded }
            .padding(AppDimens.CardPadding),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = memory.text,
                style = AppTypography.Body.copy(textDirection = TextDirection.Content),
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(AppDimens.Space8))
            Text(text = memory.date, style = AppTypography.Caption.copy(textDirection = TextDirection.Content), color = PicoColors.current.TextTertiary)
        }
        Spacer(Modifier.width(AppDimens.Space10))
        Box(
            modifier = Modifier
                .size(AppDimens.CircleButton)
                .clip(AppShapes.IconButton)
                .pressClickable(AppShapes.IconButton, onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(PicoIcons.Delete), contentDescription = stringResource(R.string.delete_memory), tint = PicoColors.current.Error)
        }
    }
}

@Composable
private fun MemoryEmpty() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Mascot(size = 84.dp)
        Spacer(Modifier.height(AppDimens.Space16))
        Text(text = stringResource(R.string.nothing_saved_yet), style = AppTypography.Heading, textAlign = TextAlign.Center)
        Text(
            text = stringResource(R.string.pico_will_remember_useful_things_as_you_chat),
            style = AppTypography.Body,
            color = PicoColors.current.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MemoryError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = stringResource(R.string.memory_could_not_load), style = AppTypography.Heading)
        Spacer(Modifier.height(AppDimens.Space8))
        Text(text = stringResource(R.string.check_your_connection_and_try_again), style = AppTypography.Body, color = PicoColors.current.TextSecondary)
        Spacer(Modifier.height(AppDimens.Space20))
        PicoSecondaryButton(text = stringResource(R.string.retry), onClick = onRetry)
    }
}

@Composable
private fun MemorySkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(AppDimens.Space12)) {
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(AppShapes.ChatCard)
                    .background(PicoColors.current.Surface),
            )
        }
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760)
@Composable
private fun MemoryPreview() {
    PicoTheme { MemorySheet(onDismiss = {}) }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 760, locale = "ur")
@Composable
private fun MemoryRtlPreview() {
    PicoTheme { MemorySheet(onDismiss = {}) }
}
