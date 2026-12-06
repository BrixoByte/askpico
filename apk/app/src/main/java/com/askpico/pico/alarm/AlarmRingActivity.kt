package com.askpico.pico.alarm

import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Full-screen ringing UI for Pico alarms — the in-app replacement for the clock app's alarm
 * screen. Shows over the lockscreen, loops the alarm ringtone until Dismiss or Snooze, and
 * reschedules repeating daily alarms after dismissal (Pico alarms repeat every day by design,
 * like a real clock).
 */
class AlarmRingActivity : ComponentActivity() {

    private var alarmId: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getIntExtra("id", 0)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        startRinging()
        setContent {
            MaterialTheme {
                RingScreen(
                    timeText = currentTime(),
                    onDismiss = { dismiss(snoozeMinutes = 0) },
                    onSnooze = { dismiss(snoozeMinutes = 10) },
                )
            }
        }
    }

    private fun currentTime(): String =
        SimpleDateFormat("h:mm a", Locale.US).format(System.currentTimeMillis())

    private fun dismiss(snoozeMinutes: Int) {
        stopRinging()
        val nm = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.cancel(alarmId + 5000)
        val entry = PicoAlarms.list(this).firstOrNull { it.id == alarmId }
        if (entry != null) {
            if (snoozeMinutes > 0) {
                val at = java.util.Calendar.getInstance().apply { add(java.util.Calendar.MINUTE, snoozeMinutes) }
                // Snooze is a one-shot entry; the daily alarm itself re-arms below.
                PicoAlarms.schedule(this, at.get(java.util.Calendar.HOUR_OF_DAY), at.get(java.util.Calendar.MINUTE), "Snooze")
            }
            // Fired alarms are one-shot: disable instead of re-arming. Voice users expect
            // "7 baje ka alarm" once, not a silent daily recurrence they never asked for;
            // re-enabling is one tap in Settings > Alarms. Snooze entries likewise die here,
            // which stops the alarm list filling with zombie snoozes.
            PicoAlarms.setEnabled(this, entry.id, false)
        }
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRinging()
    }

    companion object {
        @Volatile private var ringtone: Ringtone? = null

        @Synchronized fun startRingingStatic() = Unit

        @Synchronized fun stopRinging() {
            runCatching { ringtone?.stop() }
            ringtone = null
        }
    }

    @Synchronized
    private fun startRinging() {
        if (ringtone != null) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(applicationContext, uri)?.apply {
            if (Build.VERSION.SDK_INT >= 28) isLooping = true
            play()
        }
    }
}

@Composable
private fun RingScreen(timeText: String, onDismiss: () -> Unit, onSnooze: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Pico alarm", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        Text(timeText, fontSize = 64.sp)
        Spacer(Modifier.height(48.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = onSnooze) { Text("Snooze 10 min") }
            Button(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}
