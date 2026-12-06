package com.askpico.pico.tools

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream

/**
 * QR generator (spec 3.8): ZXing core, Apache-2.0 license, offline.
 * The result shows in chat as an image with save/share buttons.
 */
object QrTool {
    fun generate(content: String, size: Int = 512): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
            for (x in 0 until size) {
                for (y in 0 until size) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
        }
    }.getOrNull()

    /** Saves into app-private storage for sharing; gallery save only after the user taps save. */
    fun saveToCache(context: Context, bitmap: Bitmap): Uri? = runCatching {
        val dir = File(context.cacheDir, "qr").apply { mkdirs() }
        val file = File(dir, "qr-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

/**
 * Image compressor (spec 3.8): system picker image in, compressed JPEG out.
 * Images never leave the phone; gallery write happens only when the user taps save
 * (scoped storage, no broad permission).
 */
object ImageCompressTool {
    fun compress(context: Context, source: Uri, quality: Int = 70, maxDimension: Int = 1600): Uri? = runCatching {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source))
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, source)
        }
        val scale = if (maxOf(bitmap.width, bitmap.height) > maxDimension) {
            maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height)
        } else 1f
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        val dir = File(context.cacheDir, "compressed").apply { mkdirs() }
        val file = File(dir, "compressed-${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { scaled.compress(Bitmap.CompressFormat.JPEG, quality, it) }
        androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

/**
 * Native mini-features (spec 7): device actions use intents. Timer and alarm actions go directly
 * to the clock; sensitive call/share actions are confirmed in Pico first.
 */
object NativeIntents {
    /** ACTION_DIAL pre-filled — the user still presses call themselves. */
    fun dial(number: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))

    fun alarm(hour: Int, minute: Int, label: String): Intent =
        Intent(android.provider.AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
            putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
            putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
        }

    fun timer(context: Context, seconds: Int, label: String): Intent {
        val intent = Intent(android.provider.AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(android.provider.AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label)
            // Creation should not pull the user out of Pico. Clock apps that honor the standard
            // SKIP_UI extra start the countdown without showing their timer screen.
            putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
        }
        // Keeping creation scoped to the clock we can later control avoids a silent mismatch on
        // Transsion devices where another clock handler could otherwise win resolution.
        if (ClockTimerController.isTranssionClockInstalled(context)) {
            intent.setPackage(ClockTimerController.TRANSSION_CLOCK_PACKAGE)
        }
        return intent
    }

    /** WhatsApp share when installed, generic sheet otherwise. */
    fun shareText(context: Context, text: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val whatsappInstalled = runCatching {
            context.packageManager.getPackageInfo("com.whatsapp", 0)
        }.isSuccess
        if (whatsappInstalled) send.setPackage("com.whatsapp")
        return Intent.createChooser(send, null)
    }

    /** Links open only when the user taps them. */
    fun openUrl(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
}
