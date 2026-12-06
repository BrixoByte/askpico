package com.askpico.pico.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.askpico.pico.alarm.PicoAlarms
import com.askpico.pico.ui.designsystem.PicoSheet
import com.askpico.pico.ui.theme.AppTypography
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * In-app alarms management (owner requirement: alarms must be visible inside Pico): every
 * alarm with its time, an on/off toggle and delete. The list refreshes live when voice
 * commands add or remove alarms while the sheet is open.
 */
@Composable
fun AlarmsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var alarms by remember { mutableStateOf(PicoAlarms.list(context)) }
    DisposableEffect(Unit) {
        val listener: () -> Unit = { alarms = PicoAlarms.list(context) }
        PicoAlarms.addChangeListener(listener)
        onDispose { }
    }
    PicoSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Alarms", style = AppTypography.Heading)
            if (alarms.isEmpty()) {
                Text(
                    "No alarms yet — hold the mic and say “set an alarm for 7 am”.",
                    style = AppTypography.Body,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            alarms.forEach { entry ->
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, entry.hour)
                    set(Calendar.MINUTE, entry.minute)
                }
                val time = SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(time, style = AppTypography.Body, modifier = Modifier.weight(1f))
                    TextButton(onClick = { PicoAlarms.remove(context, entry.id) }) {
                        Text("Delete")
                    }
                    Switch(
                        checked = entry.enabled,
                        onCheckedChange = { PicoAlarms.setEnabled(context, entry.id, it) },
                    )
                }
            }
        }
    }
}
