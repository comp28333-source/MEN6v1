package com.blik.mmenu.util

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.app.ActivityManager
import android.content.IntentFilter
import android.media.AudioManager
import android.net.TrafficStats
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
import com.blik.mmenu.model.WidgetProviderItem
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.ceil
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

    fun applyScreenOrientation(activity: Activity, mode: String) {
        val target = when (mode) {
            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        if (activity.requestedOrientation != target) {
            activity.requestedOrientation = target
        }
    }

    fun isDefaultLauncher(context: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun openHomeLauncherSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val intent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }
}


data class SystemLiveStatus(
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val isOnline: Boolean = false,
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val isAirplane: Boolean = false,
    val isBluetoothOn: Boolean = false,
    val ringerMode: Int = AudioManager.RINGER_MODE_NORMAL,
    val freeRamMb: Int = 0
)

object DeviceStatsUtils {
    private const val CHANNEL_ID = "mmenu6_blocks_channel"


    fun collectLiveStatus(context: Context): SystemLiveStatus {
        var batPct = 100
        var charging = false
        var tempC = 0f
        runCatching {
            val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batIntent != null) {
                val lvl = batIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = batIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (lvl >= 0) batPct = ((lvl * 100f) / scale).roundToInt().coerceIn(0, 100)
                val status = batIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val plugged = batIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                charging = status == BatteryManager.BATTERY_STATUS_CHARGING || plugged != 0
                tempC = batIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            } else {
                batPct = getBatteryPercent(context)
            }
        }

        var online = false
        var wifi = false
        var cellular = false
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val net = cm?.activeNetwork
            val caps = if (net != null) cm.getNetworkCapabilities(net) else null
            if (caps != null) {
                online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            }
        }

        val airplane = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)

        val btOn = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.BLUETOOTH_ON, 0) != 0
        }.getOrDefault(false)

        val ringer = runCatching {
            (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager).ringerMode
        }.getOrDefault(AudioManager.RINGER_MODE_NORMAL)

        val freeRam = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            (mi.availMem / (1024L * 1024L)).toInt()
        }.getOrDefault(0)

        return SystemLiveStatus(
            batteryPct = batPct,
            isCharging = charging,
            batteryTempC = tempC,
            isOnline = online,
            isWifi = wifi,
            isCellular = cellular,
            isAirplane = airplane,
            isBluetoothOn = btOn,
            ringerMode = ringer,
            freeRamMb = freeRam
        )
    }

    fun formatNetSpeed(bytesPerSec: Long): String {
        val b = bytesPerSec.coerceAtLeast(0L)
        return when {
            b < 1024L -> "${b}Б/с"
            b < 1024L * 1024L -> "${b / 1024L}К/с"
            else -> String.format("%.1fМ/с", b / (1024.0 * 1024.0))
        }
    }


    fun getRamUsageSummary(context: Context): Triple<Int, Int, Int> {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val totalMb = (mi.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1)
            val availMb = (mi.availMem / (1024L * 1024L)).toInt().coerceAtLeast(0)
            val usedPct = (((totalMb - availMb) * 100f) / totalMb).roundToInt().coerceIn(0, 100)
            Triple(availMb, totalMb, usedPct)
        }.getOrDefault(Triple(0, 100, 0))
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun optimizeDeviceMemory(context: Context): Triple<Int, Int, Int> {
        val before = getRamUsageSummary(context).first
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val pm = context.packageManager
            val apps = pm.getInstalledApplications(0)
            for (ai in apps) {
                val pkg = ai.packageName
                if (pkg == context.packageName || pkg.contains("termux") || pkg.contains("systemui")) continue
                if ((ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) continue
                runCatching { am.killBackgroundProcesses(pkg) }
            }
        }
        runCatching {
            System.runFinalization()
            System.gc()
        }
        val (afterAvail, totalMb, usedPct) = getRamUsageSummary(context)
        val freedMb = (afterAvail - before).coerceAtLeast(0)
        return Triple(freedMb, afterAvail, usedPct)
    }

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
                .setContentTitle(title.ifBlank { "blLauncher" })
                .setContentText(text)
                .setAutoCancel(true)
                .build()
            nm.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(), notif)
        }
    }
}

object AppLauncherUtils {
    private val appIconCache = LruCache<String, ImageBitmap>(420)

    fun getCachedAppIcon(packageName: String): ImageBitmap? =
        if (packageName.isBlank()) null else appIconCache.get(packageName)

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
            val bmp = drawable.toBitmap(96, 96, Bitmap.Config.ARGB_8888).asImageBitmap()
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

    fun evictAppIcon(packageName: String) {
        if (packageName.isNotBlank()) appIconCache.remove(packageName)
    }

    fun isSystemOnlyApp(context: Context, packageName: String): Boolean {
        return runCatching {
            val ai = context.packageManager.getApplicationInfo(packageName, 0)
            val isSys = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdSys = (ai.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            isSys && !isUpdSys
        }.getOrDefault(false)
    }

    fun uninstallAndroidApp(context: Context, packageName: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(context: Context, packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

object WidgetUtils {
    private val previewCache = LruCache<String, ImageBitmap>(120)

    fun getCachedPreview(key: String): ImageBitmap? = previewCache.get(key)

    fun loadWidgetPreviewBitmap(context: Context, providerPackage: String, providerClass: String): ImageBitmap? {
        val key = "$providerPackage/$providerClass"
        previewCache.get(key)?.let { return it }
        return runCatching {
            val awm = AppWidgetManager.getInstance(context)
            val info = awm.installedProviders.firstOrNull {
                it.provider.packageName == providerPackage && it.provider.className == providerClass
            } ?: return null
            val drawable = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) ?: return null
            val w = drawable.intrinsicWidth.coerceIn(96, 480)
            val h = drawable.intrinsicHeight.coerceIn(96, 360)
            val bmp = drawable.toBitmap(w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
            previewCache.put(key, bmp)
            bmp
        }.getOrNull()
    }

    fun loadInstalledWidgets(context: Context): List<WidgetProviderItem> {
        val pm = context.packageManager
        val awm = AppWidgetManager.getInstance(context)
        val providers = awm.installedProviders
        val result = ArrayList<WidgetProviderItem>(providers.size)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        for (info in providers) {
            val pkg = info.provider.packageName
            val cls = info.provider.className
            val label = runCatching { info.loadLabel(pm) }.getOrNull()?.trim().takeUnless { it.isNullOrEmpty() } ?: cls.substringAfterLast('.')
            val appLabel = runCatching {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString()
            }.getOrDefault(pkg)
            val minWdp = (info.minWidth / density).roundToInt()
            val minHdp = (info.minHeight / density).roundToInt()
            val cols = ceil(minWdp / 76.0).toInt().coerceIn(1, 5)
            val rows = ceil(minHdp / 76.0).toInt().coerceIn(1, 5)
            result.add(
                WidgetProviderItem(
                    providerPackage = pkg,
                    providerClass = cls,
                    label = label,
                    appLabel = appLabel,
                    minCols = cols,
                    minRows = rows
                )
            )
        }
        result.sortWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
        return result
    }
}

object ImageAndFileUtils {
    private val imageCache = LruCache<String, ImageBitmap>(64)

    fun decodeBase64ToImageBitmap(raw: String): ImageBitmap? {
        if (raw.isBlank()) return null
        val key = if (raw.startsWith("file://")) raw else (raw.length.toString() + ":" + raw.hashCode() + ":" + raw.takeLast(32))
        imageCache.get(key)?.let { return it }
        return runCatching {
            val bmp = if (raw.startsWith("file://")) {
                BitmapFactory.decodeFile(raw.removePrefix("file://"))
            } else {
                val base64Part = raw.substringAfter("base64,", raw)
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } ?: return null
            val img = bmp.asImageBitmap()
            imageCache.put(key, img)
            img
        }.getOrNull()
    }


    fun saveVideoUriToMediaFile(context: Context, uri: Uri): String? {
        return runCatching {
            val mediaDir = java.io.File(context.filesDir, "media").apply { mkdirs() }
            mediaDir.listFiles { f -> f.name.startsWith("wallpaper_vid_") }?.forEach { it.delete() }
            val outFile = java.io.File(mediaDir, "wallpaper_vid_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output, 65536)
                }
            }
            if (outFile.exists() && outFile.length() > 0) outFile.absolutePath else null
        }.getOrNull()
    }

    fun saveImageUriToMediaFile(context: Context, uri: Uri, maxDim: Int, useJpeg: Boolean): String? {
        return runCatching {
            val mediaDir = java.io.File(context.filesDir, "media").apply { mkdirs() }
            val ext = if (useJpeg) "jpg" else "png"
            val outFile = java.io.File(mediaDir, "img_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val orig = BitmapFactory.decodeStream(stream) ?: return null
                val scale = min(1f, maxDim.toFloat() / maxOf(orig.width, orig.height).toFloat())
                val w = maxOf(1, (orig.width * scale).roundToInt())
                val h = maxOf(1, (orig.height * scale).roundToInt())
                val scaled = if (scale < 1f) Bitmap.createScaledBitmap(orig, w, h, true) else orig
                outFile.outputStream().use { fos ->
                    if (useJpeg) scaled.compress(Bitmap.CompressFormat.JPEG, 86, fos)
                    else scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                if (scaled !== orig) scaled.recycle()
                orig.recycle()
            }
            "file://${outFile.absolutePath}"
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
        cm.setPrimaryClip(ClipData.newPlainText("blLauncher", text))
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

class LauncherAppWidgetHostView(context: Context) : android.appwidget.AppWidgetHostView(context) {
    var onLongPressTrigger: (() -> Unit)? = null
    private var downX = 0f
    private var downY = 0f
    private var triggered = false
    private val touchSlop by lazy { android.view.ViewConfiguration.get(context).scaledTouchSlop }
    private val uiHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val longPressTask = Runnable {
        triggered = true
        onLongPressTrigger?.invoke()
    }

    override fun onInterceptTouchEvent(ev: android.view.MotionEvent): Boolean {
        when (ev.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                triggered = false
                downX = ev.x
                downY = ev.y
                uiHandler.removeCallbacks(longPressTask)
                uiHandler.postDelayed(longPressTask, 580L)
            }
            android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                uiHandler.removeCallbacks(longPressTask)
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                if (kotlin.math.hypot((ev.x - downX).toDouble(), (ev.y - downY).toDouble()) > touchSlop * 0.55f) {
                    uiHandler.removeCallbacks(longPressTask)
                }
            }
            android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                uiHandler.removeCallbacks(longPressTask)
            }
        }
        return triggered
    }

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(longPressTask)
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (!hasWindowFocus) uiHandler.removeCallbacks(longPressTask)
        super.onWindowFocusChanged(hasWindowFocus)
    }
}
