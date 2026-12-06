package com.askpico.pico.tools

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * TECNO/Transsion Clock integration.
 *
 * Android's public SET_TIMER contract creates a timer but returns no timer id, so portable cancel is
 * impossible. Transsion Clock exposes its alarm broadcast receiver and, for timers created through
 * SET_TIMER, the new timer is id 0 because that flow clears existing timers first. Keep this strictly
 * scoped to that package; other clock apps fall back to creation-only behavior.
 */
object ClockTimerController {
    const val TRANSSION_CLOCK_PACKAGE = "com.transsion.deskclock"
    private const val ALARM_RECEIVER = "com.transsion.deskclock.alarms.AlarmBroadcastReceiver"
    private const val ACTION_RESET_TIMER = "com.android.deskclock.action.RESET_TIMER"
    private const val EXTRA_TIMER_ID = "com.android.deskclock.extra.TIMER_ID"
    private const val PICO_CREATED_TIMER_ID = 0

    fun isTranssionClockInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(TRANSSION_CLOCK_PACKAGE, 0)
    }.isSuccess

    /** Returns true when the device-specific stop command was delivered to Transsion Clock. */
    fun stopCreatedTimer(context: Context): Boolean {
        if (!isTranssionClockInstalled(context)) return false
        val intent = Intent(ACTION_RESET_TIMER)
            .setComponent(ComponentName(TRANSSION_CLOCK_PACKAGE, ALARM_RECEIVER))
            .putExtra(EXTRA_TIMER_ID, PICO_CREATED_TIMER_ID)
        return runCatching {
            context.sendBroadcast(intent)
            true
        }.getOrDefault(false)
    }
}
