package com.askpico.pico.tools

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
 * Pico-owned alarms (owner decision after the TECNO clock ignored every dismiss path):
 * Android gives apps no power over the clock app's private alarm database — setting worked,
 * cancelling never can. So Pico keeps its own alarms via AlarmManager.setAlarmClock (always
 * allowed, doze-proof, shows as the device's next alarm), which makes cancel/edit exact and
 * total. Ringing is a looping alarm-category notification with a Dismiss action.
 */
object PicoAlarms {
    private const val PREFS = "pico-alarms"
    private const val KEY = "alarms"
    const val CHANNEL = "pico-alarms"
    const val ACTION_RING = "com.askpico.pico.ALARM_RING"
    const val ACTION_DISMISS = "com.askpico.pico.ALARM_DISMISS"

    data class Entry(val id: Int, val hour: Int, val minute: Int, val label: String)

    private fun load(context: Context): MutableList<Entry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val out = mutableListOf<Entry>()
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Entry(o.getInt("id"), o.getInt("hour"), o.getInt("minute"), o.optString("label", "Pico")))
        }
        return out
    }

    private fun save(context: Context, entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().put("id", e.id).put("hour", e.hour).put("minute", e.minute).put("label", e.label))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun list(context: Context): List<Entry> = load(context)

    private fun ringIntent(context: Context, id: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, id, Intent(ACTION_RING).setPackage(context.packageName).putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Schedules the next occurrence of hour:minute as a Pico alarm; returns the entry. */
    fun schedule(context: Context, hour: Int, minute: Int, label: String): Entry {
        val entries = load(context)
        val id = (entries.maxOfOrNull { it.id } ?: 0) + 1
        val trigger = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showIntent = PendingIntent.getActivity(
            context, id, context.packageManager.getLaunchIntentForPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(trigger.timeInMillis, showIntent), ringIntent(context, id))
        val entry = Entry(id, hour, minute, label)
        entries.add(entry)
        save(context, entries)
        return entry
    }

    /**
     * Cancels alarms: exact time match wins when given ("9 baje wala"), otherwise the next
     * upcoming Pico alarm. Returns how many were cancelled.
     */
    fun cancel(context: Context, hour: Int?, minute: Int?): Int {
        val entries = load(context)
        if (entries.isEmpty()) return 0
        val victims = if (hour != null) {
            entries.filter { it.hour == hour && (minute == null || it.minute == minute) }
        } else {
            val now = System.currentTimeMillis()
            val sorted = entries.sortedBy { e ->
                val t = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, e.hour); set(Calendar.MINUTE, e.minute)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
                }
                t.timeInMillis
            }
            sorted.take(1)
        }
        if (victims.isEmpty()) return 0
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        victims.forEach { am.cancel(ringIntent(context, it.id)) }
        save(context, entries.filter { e -> victims.none { it.id == e.id } })
        return victims.size
    }

    /** Re-arms every stored alarm — needed after reboot because AlarmManager wipes schedules. */
    fun rearmAll(context: Context) {
        load(context).forEach { e ->
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(ringIntent(context, e.id))
            val trigger = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, e.hour)
                set(Calendar.MINUTE, e.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
            }
            val showIntent = PendingIntent.getActivity(
                context, e.id, context.packageManager.getLaunchIntentForPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(trigger.timeInMillis, showIntent), ringIntent(context, e.id))
        }
    }

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val channel = NotificationChannel(CHANNEL, "Pico alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }
}

/** Fired by AlarmManager at the alarm time: posts a looping alarm notification. */
class PicoAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            PicoAlarms.ACTION_RING -> {
                PicoAlarms.ensureChannel(context)
                val entryId = intent.getIntExtra("id", 0)
                val entry = PicoAlarms.list(context).firstOrNull { it.id == entryId } ?: return
                val dismiss = PendingIntent.getBroadcast(
                    context, entryId + 10000,
                    Intent(PicoAlarms.ACTION_DISMISS).setPackage(context.packageName).putExtra("id", entryId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val open = PendingIntent.getActivity(
                    context, entryId, context.packageManager.getLaunchIntentForPackage(context.packageName),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val time = "%d:%02d".format(entry.hour, entry.minute)
                val notification = androidx.core.app.NotificationCompat.Builder(context, PicoAlarms.CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("Pico alarm — $time")
                    .setContentText(entry.label)
                    .setCategory(android.app.Notification.CATEGORY_ALARM)
                    .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM))
                    .setVibrate(longArrayOf(0, 500, 500, 500))
                    .setContentIntent(open)
                    .addAction(0, "Dismiss", dismiss)
                    .build()
                // INSISTENT loops the alarm sound until the user dismisses — like a real clock.
                notification.flags = notification.flags or android.app.Notification.FLAG_INSISTENT
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(entryId + 5000, notification)
            }
            PicoAlarms.ACTION_DISMISS -> {
                val entryId = intent.getIntExtra("id", 0)
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(entryId + 5000)
                // One-shot alarm: drop it from the store once it has rung and been dismissed.
                val rest = PicoAlarms.list(context).filter { it.id != entryId }
                val arr = JSONArray()
                rest.forEach { e ->
                    arr.put(JSONObject().put("id", e.id).put("hour", e.hour).put("minute", e.minute).put("label", e.label))
                }
                context.getSharedPreferences("pico-alarms", Context.MODE_PRIVATE).edit().putString("alarms", arr.toString()).apply()
            }
        }
    }
}

/** Alarms vanish from AlarmManager on reboot; re-arm everything Pico owns. */
class PicoBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) PicoAlarms.rearmAll(context)
    }
}
