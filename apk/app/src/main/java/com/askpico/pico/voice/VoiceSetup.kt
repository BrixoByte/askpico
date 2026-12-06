package com.askpico.pico.voice

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.tts.TextToSpeech
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/** Voice data install + check helpers (spec 5.6). */
object VoiceSetup {
    /** Opens the system TTS download screen. The user must allow manually; the app cannot. */
    fun installIntent(): Intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

    /** Re-check after returning from the install screen. */
    fun checkIntent(): Intent = Intent(TextToSpeech.Engine.ACTION_CHECK_TTS_DATA)
}

/** Mic permission helpers (spec 5.2, M19): rationale first, system popup only on the first hold. */
object VoicePermission {
    const val RECORD = Manifest.permission.RECORD_AUDIO

    fun granted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, RECORD) == PackageManager.PERMISSION_GRANTED

    /** False after "don't ask again": the UI must offer the Settings path instead. */
    fun canAskAgain(activity: Activity): Boolean =
        ActivityCompat.shouldShowRequestPermissionRationale(activity, RECORD)

    fun settingsIntent(context: Context): Intent =
        Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", context.packageName, null),
        )
}
