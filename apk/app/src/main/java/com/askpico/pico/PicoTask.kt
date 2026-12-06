package com.askpico.pico

import android.app.ActivityManager
import android.content.Context
import android.content.Intent

/** Tracks Pico's single task so device actions can return the user to it when Android allows it. */
object PicoTask {
    @Volatile private var taskId = -1
    @Volatile var foreground = false
        private set

    fun capture(activity: MainActivity) {
        taskId = activity.taskId
        foreground = true
    }

    fun backgrounded() {
        foreground = false
    }

    fun bringToFront(context: Context): Boolean {
        val id = taskId
        if (id < 0) return false
        val manager = context.getSystemService(ActivityManager::class.java) ?: return startToFront(context)
        val reordered = runCatching {
            manager.moveTaskToFront(id, ActivityManager.MOVE_TASK_NO_USER_ACTION)
            true
        }.getOrDefault(false)
        return reordered || startToFront(context)
    }

    fun startToFront(context: Context): Boolean {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
