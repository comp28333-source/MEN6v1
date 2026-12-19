package com.blik.mmenu.util

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Base64
import android.util.LruCache
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.blik.mmenu.model.InstalledAppInfo
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.min
import kotlin.math.roundToInt

object SecurityUtils {
    fun hashPassword(pwd: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pwd.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "s256:$hex"
    }

    fun verifyPassword(pwd: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) return true
        return if (storedHash.startsWith("s256:")) {
            hashPassword(pwd) == storedHash
        } else {
            legacySimpleHash(pwd) == storedHash
        }
    }

    private fun legacySimpleHash(str: String): String {
        var h1 = (0xdeadbeef.toInt()) xor str.length
        var h2 = (0x41c6ce57) xor str.length
        for (i in str.indices) {
            val ch = str[i].code
            h1 = (h1 xor ch) * 2654435761.toInt()
            h2 = (h2 xor ch) * 1597334677
        }
        h1 = ((h1 xor (h1 ushr 16)) * 2246822507.toInt()) xor ((h2 xor (h2 ushr 13)) * 3266489909.toInt())
        h2 = ((h2 xor (h2 ushr 16)) * 2246822507.toInt()) xor ((h1 xor (h1 ushr 13)) * 3266489909.toInt())
        val combined = 4294967296L * (2097151 and h2).toLong() + (h1.toLong() and 0xffffffffL)
        return combined.toString(36)
    }

    fun canUseBiometric(context: Context): Boolean {
        val bm = BiometricManager.from(context)
        val res = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
        return res == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                ) {
                    onError(errString.toString())
                }
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Ввести код")
            .build()
        prompt.authenticate(info)
    }
}

object SystemBarsUtils {
    fun applyImmersiveMode(activity: Activity) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun setFlagSecure(activity: Activity, enabled: Boolean) {
        if (enabled) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun setSystemLauncherEnabled(context: Context, enabled: Boolean, openChooser: Boolean = false) {
        val pm = context.packageManager
        val comp = ComponentName(context.packageName, "${context.packageName}.HomeLauncherAlias")
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        pm.setComponentEnabledSetting(comp, state, PackageManager.DONT_KILL_APP)
        if (enabled && openChooser) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}

object DeviceStatsUtils {
    private const val CHANNEL_ID = "mmenu6_blocks_channel"

    fun getBatteryPercent(context: Context): Int {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return 100
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun vibrate(context: Context, ms: Long = 20L) {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vib.vibrate(VibrationEffect.createOneShot(ms.coerceIn(5L, 500L), VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun sendNotification(context: Context, title: String, text: String) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(CHANNEL_ID, "Уведомления блоков", NotificationManager.IMPORTANCE_DEFAULT)
            nm.createNotificationChannel(ch)
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title.ifBlank { "mMenu6" })
                .setContentText(text)
                .setAutoCancel(true)
                .build()
            nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notif)
        }
    }
}

object AppLauncherUtils {
    private val appIconCache = LruCache<String, ImageBitmap>(120)

    fun loadInstalledApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolves = pm.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        val result = ArrayList<InstalledAppInfo>(resolves.size)
        for (ri in resolves) {
            val pkg = ri.activityInfo.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            result.add(InstalledAppInfo(packageName = pkg, label = label))
        }
        result.sortBy { it.label.lowercase() }
        return result
    }

    fun getAppIconBitmap(context: Context, packageName: String): ImageBitmap? {
        if (packageName.isBlank()) return null
        appIconCache.get(packageName)?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = drawable.toBitmap(144, 144, Bitmap.Config.ARGB_8888).asImageBitmap()
            appIconCache.put(packageName, bmp)
            bmp
        }.getOrNull()
    }

    fun launchAndroidApp(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

object ImageAndFileUtils {
    private val imageCache = LruCache<String, ImageBitmap>(48)

    fun decodeBase64ToImageBitmap(raw: String): ImageBitmap? {
        if (raw.isBlank()) return null
        val key = raw.length.toString() + ":" + raw.take(40)
        imageCache.get(key)?.let { return it }
        return runCatching {
            val base64Part = raw.substringAfter("base64,", raw)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val img = bmp.asImageBitmap()
            imageCache.put(key, img)
            img
        }.getOrNull()
    }

    fun encodeUriToDataUrl(context: Context, uri: Uri, maxDim: Int, useJpeg: Boolean): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val orig = BitmapFactory.decodeStream(stream) ?: return null
                val scale = min(1f, maxDim.toFloat() / maxOf(orig.width, orig.height).toFloat())
                val w = maxOf(1, (orig.width * scale).roundToInt())
                val h = maxOf(1, (orig.height * scale).roundToInt())
                val scaled = if (scale < 1f) Bitmap.createScaledBitmap(orig, w, h, true) else orig
                val out = ByteArrayOutputStream()
                val mime = if (useJpeg) {
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    "image/jpeg"
                } else {
                    scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
                    "image/png"
                }
                if (scaled !== orig) scaled.recycle()
                orig.recycle()
                "data:$mime;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
        }.getOrNull()
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("mMenu6", text))
    }

    fun readFromClipboard(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()
    }

    fun formatBytes(bytes: Long): String {
        val kb = maxOf(1L, bytes / 1024L)
        return if (kb >= 1024L) String.format("%.2f МБ", kb / 1024.0) else "$kb КБ"
    }
}
