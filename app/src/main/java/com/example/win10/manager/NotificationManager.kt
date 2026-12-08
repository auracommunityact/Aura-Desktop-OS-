package com.example.win10.manager

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import com.example.win10.model.SystemNotification
import com.example.win10.model.SystemTelemetry
import com.example.win10.model.Win10AppId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class NotificationManager(private val context: Context) {
    private val _notifications = MutableStateFlow<List<SystemNotification>>(emptyList())
    val notifications: StateFlow<List<SystemNotification>> = _notifications.asStateFlow()

    private val _telemetry = MutableStateFlow(SystemTelemetry())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _focusAssist = MutableStateFlow(false)
    val focusAssist: StateFlow<Boolean> = _focusAssist.asStateFlow()

    fun pushNotification(appId: Win10AppId, title: String, body: String) {
        if (_focusAssist.value && appId != Win10AppId.SETTINGS) return
        val item = SystemNotification(appId = appId, title = title, body = body)
        _notifications.update { (listOf(item) + it).take(30) }
    }

    fun dismissNotification(id: String) {
        _notifications.update { list -> list.filterNot { it.id == id } }
    }

    fun clearAll() {
        _notifications.value = emptyList()
    }

    fun markAllRead() {
        _notifications.update { list -> list.map { it.copy(isRead = true) } }
    }

    fun toggleFocusAssist() {
        val next = !_focusAssist.value
        _focusAssist.value = next
        _telemetry.update { it.copy(focusAssistEnabled = next) }
    }

    fun refreshTelemetry() {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = if (activeNet != null) cm.getNetworkCapabilities(activeNet) else null
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val isEth = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val netLabel = when {
            isWifi -> "Wi-Fi Connected"
            isEth -> "Ethernet Connected"
            isCell -> "Mobile Network"
            else -> "No Internet"
        }

        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val maxVol = (audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
        val curVol = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8
        val volPct = ((curVol * 100) / maxVol).coerceIn(0, 100)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val rt = Runtime.getRuntime()
        val heapUsed = rt.totalMemory() - rt.freeMemory()
        val heapMax = rt.maxMemory()

        val stat = StatFs(Environment.getDataDirectory().path)

        _telemetry.value = SystemTelemetry(
            batteryPercent = pct,
            isCharging = charging,
            wifiConnected = isWifi || isCell || isEth,
            networkLabel = netLabel,
            mediaVolumePercent = volPct,
            isMuted = curVol == 0,
            focusAssistEnabled = _focusAssist.value,
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            appHeapUsedBytes = heapUsed,
            appHeapMaxBytes = heapMax,
            internalTotalBytes = stat.totalBytes,
            internalFreeBytes = stat.availableBytes,
            cpuCores = rt.availableProcessors()
        )
    }

    fun setMediaVolumePercent(percent: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val clamped = percent.coerceIn(0, 100)
        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped * maxVol) / 100f).toInt().coerceIn(0, maxVol)
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: SecurityException) {
            // Do Not Disturb mode may restrict volume changes on some Android devices
        }
        refreshTelemetry()
    }

    fun openAndroidSystemSetting(action: String): Boolean {
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
