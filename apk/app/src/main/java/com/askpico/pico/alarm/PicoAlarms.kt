package com.askpico.pico.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Pico's own alarm system — fully in-app (owner decision): storage, scheduling, ringing and
 * management all live inside Pico; the phone's clock app is never touched. Scheduling uses
 * AlarmManager.setAlarmClock, which the system fires even when the app process is dead and
 * which survives swipe-away; a boot receiver re-arms everything after restart. Ringing is a
 * full-screen activity over the lockscreen with looping sound, plus a heads-up notification
 * as the entry point when the screen is off or the app is in background.
 */
object PicoAlarms {
    private const val PREFS = "pico-alarms"
    private const val KEY = "alarms"
    const val CHANNEL = "pico-alarms"
    const val ACTION_RING = "com.askpico.pico.ALARM_RING"
    const val ACTION_STOP = "com.askpico.pico.ALARM_STOP"

    data class Entry(val id: Int, val hour: Int, val minute: Int, val label: String, val enabled: Boolean = true)

    private val listeners = mutableListOf<() -> Unit>()

    /** In-app screens recompose when the alarm list changes. */
    fun addChangeListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    private fun notifyChanged() = listeners.forEach { runCatching { it() } }

    fun list(context: Context): List<Entry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val out = mutableListOf<Entry>()
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(
                Entry(
                    o.getInt("id"), o.getInt("hour"), o.getInt("minute"),
                    o.optString("label", "Pico"), o.optBoolean("enabled", true),
                ),
            )
        }
        return out.sortedBy { it.hour * 60 + it.minute }
    }

    private fun save(context: Context, entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().put("id", e.id).put("hour", e.hour).put("minute", e.minute)
                    .put("label", e.label).put("enabled", e.enabled),
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        notifyChanged()
    }

    private fun ringIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id, Intent(ACTION_RING).setPackage(context.packageName).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun nextTrigger(hour: Int, minute: Int): Long {
        val trigger = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        return trigger.timeInMillis
    }

    private fun arm(context: Context, entry: Entry) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showIntent = PendingIntent.getActivity(
            context, entry.id,
            Intent(context, AlarmRingActivity::class.java).putExtra("id", entry.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.setAlarmClock(
            AlarmManager.AlarmClockInfo(nextTrigger(entry.hour, entry.minute), showIntent),
            ringIntent(context, entry.id),
        )
    }

    /** Creates and arms a new alarm; returns the entry. */
    fun schedule(context: Context, hour: Int, minute: Int, label: String = "Pico"): Entry {
        val entries = list(context).toMutableList()
        val id = (entries.maxOfOrNull { it.id } ?: 0) + 1
        val entry = Entry(id, hour, minute, label)
        entries.add(entry)
        save(context, entries)
        arm(context, entry)
        return entry
    }

    /** Voice/in-app cancel. Exact time match wins when given; otherwise the next upcoming. */
    fun cancel(context: Context, hour: Int?, minute: Int?): Int {
        val entries = list(context)
        if (entries.isEmpty()) return 0
        val victims = if (hour != null) {
            entries.filter { it.hour == hour && (minute == null || it.minute == minute) }
        } else {
            entries.filter { it.enabled }.take(1)
        }
        if (victims.isEmpty()) return 0
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        victims.forEach { am.cancel(ringIntent(context, it.id)) }
        save(context, entries.filter { e -> victims.none { it.id == e.id } })
        return victims.size
    }

    fun remove(context: Context, id: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(ringIntent(context, id))
        save(context, list(context).filter { it.id != id })
    }

    fun setEnabled(context: Context, id: Int, enabled: Boolean) {
        val entries = list(context).map { if (it.id == id) it.copy(enabled = enabled) else it }
        save(context, entries)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (enabled) {
            entries.firstOrNull { it.id == id }?.let { arm(context, it) }
        } else {
            am.cancel(ringIntent(context, id))
        }
    }

    /** Re-arms all enabled alarms — after reboot or app update. */
    fun rearmAll(context: Context) {
        list(context).filter { it.enabled }.forEach { arm(context, it) }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Pico alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            },
        )
    }
}

/** Fired by the system at alarm time — even when the app process is dead. */
class AlarmRingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PicoAlarms.ACTION_RING) return
        val id = intent.getIntExtra("id", 0)
        val entry = PicoAlarms.list(context).firstOrNull { it.id == id } ?: return
        PicoAlarms.ensureChannel(context)

        // Full-screen ringing activity over the lockscreen; the notification is the visible
        // entry point in the shade and carries the same full-screen intent for heads-up.
        val fullScreen = PendingIntent.getActivity(
            context, id,
            Intent(context, AlarmRingActivity::class.java).putExtra("id", id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val time = "%d:%02d".format(entry.hour, entry.minute)
        val notification = androidx.core.app.NotificationCompat.Builder(context, PicoAlarms.CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Pico alarm — $time")
            .setContentText("Tap to dismiss")
            .setCategory(android.app.Notification.CATEGORY_ALARM)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id + 5000, notification)

        // If full-screen launch is blocked, the activity is still started directly as a
        // fallback — worst case the notification carries the user to it.
        runCatching {
            context.startActivity(
                Intent(context, AlarmRingActivity::class.java).putExtra("id", id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/** Notification tap/Stop action target and boot re-arming. */
class AlarmSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> PicoAlarms.rearmAll(context)
            PicoAlarms.ACTION_STOP -> {
                val id = intent.getIntExtra("id", 0)
                AlarmRingActivity.stopRinging()
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(id + 5000)
            }
        }
    }
}
