package com.blik.mmenu.util

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.roundToInt

class BlAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun lockNow(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        } else false
    }

    fun expandShade(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    companion object {
        @Volatile
        var instance: BlAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val target = "${context.packageName}/${BlAccessibilityService::class.java.name}"
            return enabled.split(':').any { it.equals(target, ignoreCase = true) || it.contains(BlAccessibilityService::class.java.simpleName) }
        }

        fun openSettings(context: Context) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }

        @SuppressLint("WrongConstant", "PrivateApi")
        fun expandNotificationPanel(context: Context): Boolean {
            instance?.let { if (it.expandShade()) return true }
            return runCatching {
                val sbService = context.getSystemService("statusbar") ?: return false
                val sbClass = Class.forName("android.app.StatusBarManager")
                sbClass.getMethod("expandNotificationsPanel").invoke(sbService)
                true
            }.getOrDefault(false)
        }
    }
}

class BlNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshCounts()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    private fun refreshCounts() {
        runCatching {
            val active = activeNotifications ?: emptyArray()
            val counts = mutableMapOf<String, Int>()
            for (sbn in active) {
                val flags = sbn.notification.flags
                if ((flags and Notification.FLAG_ONGOING_EVENT) != 0) continue
                if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
                val pkg = sbn.packageName ?: continue
                counts[pkg] = (counts[pkg] ?: 0) + 1
            }
            _unreadByPackage.value = counts
        }
    }

    companion object {
        private val _unreadByPackage = MutableStateFlow<Map<String, Int>>(emptyMap())
        val unreadByPackage: StateFlow<Map<String, Int>> = _unreadByPackage.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
            return flat.contains(context.packageName)
        }

        fun openSettings(context: Context) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}

class BlockAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "blLauncher"
        val text = intent.getStringExtra("text") ?: ""
        DeviceStatsUtils.sendNotification(context, title, text)
    }
}

object HardwareBridgeUtils {
    @Volatile
    private var torchIsOn = false

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    fun setTorch(context: Context, enabled: Boolean): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val camId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(camId, enabled)
            torchIsOn = enabled
            true
        }.getOrDefault(false)
    }

    fun toggleTorch(context: Context): Boolean = setTorch(context, !torchIsOn)

    fun speak(context: Context, text: String) {
        if (text.isBlank()) return
        val appCtx = context.applicationContext
        if (tts == null) {
            tts = TextToSpeech(appCtx) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = Locale.getDefault()
                    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bl_tts")
                }
            }
        } else if (ttsReady) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bl_tts")
        }
    }

    fun stopSpeak() {
        runCatching { tts?.stop() }
    }

    fun getMediaVolumePct(context: Context): Int {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 50
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return ((cur * 100f) / max).roundToInt()
    }

    fun setMediaVolumePct(context: Context, pct: Int) {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = ((pct.coerceIn(0, 100) / 100f) * max).roundToInt()
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
    }

    fun scheduleNotification(context: Context, reqId: Int, title: String, text: String, triggerAtMs: Long): Boolean {
        return runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, BlockAlarmReceiver::class.java).apply {
                putExtra("title", title)
                putExtra("text", text)
            }
            val pi = PendingIntent.getBroadcast(
                context, reqId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
            }
            true
        }.getOrDefault(false)
    }

    fun cancelNotification(context: Context, reqId: Int) {
        runCatching {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = PendingIntent.getBroadcast(
                context, reqId, Intent(context, BlockAlarmReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) am.cancel(pi)
        }
    }

    fun openSystemPanel(context: Context, panel: String) {
        val action = when (panel.lowercase()) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

data class AppShortcutEntry(val id: String, val label: String)

object AppShortcutsUtils {
    fun getAppShortcuts(context: Context, packageName: String): List<AppShortcutEntry> {
        if (packageName.isBlank()) return emptyList()
        return runCatching {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            if (!la.hasShortcutHostPermission()) return emptyList()
            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                )
            }
            val list: List<ShortcutInfo> = la.getShortcuts(query, Process.myUserHandle()) ?: emptyList()
            list.take(6).mapNotNull { sc ->
                val lbl = (sc.shortLabel ?: sc.longLabel)?.toString()?.trim()
                if (lbl.isNullOrEmpty()) null else AppShortcutEntry(sc.id, lbl)
            }
        }.getOrDefault(emptyList())
    }

    fun launchShortcut(context: Context, packageName: String, shortcutId: String): Boolean {
        return runCatching {
            val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            la.startShortcut(packageName, shortcutId, null, null, Process.myUserHandle())
            true
        }.getOrDefault(false)
    }
}
