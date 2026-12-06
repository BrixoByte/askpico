package com.askpico.pico.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.text.BidiFormatter
import com.askpico.pico.MainActivity
import com.askpico.pico.R
import java.util.Locale

/** Locale-aware notification helpers for future long-answer and voice-completion triggers. */
object PicoNotifications {
    private const val ANSWERS_CHANNEL = "answers"
    private const val VOICE_CHANNEL = "voice_replies"
    const val TIMERS_CHANNEL = "timers"

    /** Resources follow the user's in-app locale rather than only the system locale. */
    fun localizedContext(context: Context): Context {
        val locale = AppCompatDelegate.getApplicationLocales().takeUnless { it.isEmpty }?.get(0) ?: Locale.getDefault()
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    /** Recreates channel metadata after the app language changes. Channel ids stay stable. */
    fun refreshChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val localized = localizedContext(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(ANSWERS_CHANNEL, localized.getString(R.string.notification_channel_answers), NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.createNotificationChannel(
            NotificationChannel(VOICE_CHANNEL, localized.getString(R.string.notification_channel_voice), NotificationManager.IMPORTANCE_DEFAULT),
        )
        manager.createNotificationChannel(
            NotificationChannel(TIMERS_CHANNEL, localized.getString(R.string.notification_channel_timers), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    /** Direction-sensitive titles and previews are Unicode-isolated before being placed in localized chrome. */
    fun notifyLongAnswer(context: Context, notificationId: Int, chatTitle: String, preview: String) {
        // TODO(backend): Call this when a long-running answer completes while the app is backgrounded.
        val localized = localizedContext(context)
        val locale = localized.resources.configuration.locales[0] ?: Locale.getDefault()
        val formatter = BidiFormatter.getInstance(locale)
        show(
            context = context,
            localized = localized,
            id = notificationId,
            channel = ANSWERS_CHANNEL,
            title = localized.getString(R.string.notification_answer_ready_title, formatter.unicodeWrap(chatTitle)),
            text = formatter.unicodeWrap(preview),
        )
    }

    fun notifyVoiceReplyFinished(context: Context, notificationId: Int, preview: String) {
        // TODO(backend): Call this when a voice reply finishes while the app is backgrounded.
        val localized = localizedContext(context)
        val locale = localized.resources.configuration.locales[0] ?: Locale.getDefault()
        show(
            context = context,
            localized = localized,
            id = notificationId,
            channel = VOICE_CHANNEL,
            title = localized.getString(R.string.notification_voice_finished_title),
            text = BidiFormatter.getInstance(locale).unicodeWrap(preview),
        )
    }

    private fun show(context: Context, localized: Context, id: Int, channel: String, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        refreshChannels(context)
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        } ?: Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(context, id, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.pico_mascot)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .addAction(0, localized.getString(R.string.notification_open), pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
