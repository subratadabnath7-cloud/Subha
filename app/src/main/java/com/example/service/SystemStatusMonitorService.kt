package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

private const val TAG = "SystemStatusMonitor"

enum class ConnectivityType(val displayLabel: String) {
    WIFI("WI-FI"),
    CELLULAR("CELLULAR"),
    ETHERNET("ETHERNET"),
    VPN("VPN"),
    OFFLINE("OFFLINE")
}

data class DeviceSystemStatus(
    val batteryPercentage: Int = 100,
    val isCharging: Boolean = false,
    val chargingSource: String = "Standby",
    val batteryTemperatureC: Float = 28.0f,
    val isPowerSaveMode: Boolean = false,
    val connectivityType: ConnectivityType = ConnectivityType.OFFLINE,
    val isOnline: Boolean = false,
    val isMetered: Boolean = false,
    val isLowBattery: Boolean = false,
    val lowBatteryThreshold: Int = 20,
    val drainRatePerHour: Double? = null,
    val lastUpdatedAt: Long = System.currentTimeMillis()
) {
    val connectivitySummary: String
        get() = if (!isOnline) {
            "OFFLINE • No Network"
        } else if (isMetered) {
            "${connectivityType.displayLabel} • Metered"
        } else {
            "${connectivityType.displayLabel} • Connected"
        }

    val batterySummary: String
        get() = buildString {
            append("$batteryPercentage%")
            if (isCharging) {
                append(" • $chargingSource")
            } else if (isLowBattery) {
                append(" • LOW")
            } else {
                append(" • Nominal")
            }
        }
}

data class LowBatteryWarningEvent(
    val batteryPercentage: Int,
    val threshold: Int,
    val message: String,
    val triggeredAt: Long,
    val pushNotificationSent: Boolean = false
)

fun interface LowBatteryNotificationDispatcher {
    fun dispatchLowBatteryAlert(event: LowBatteryWarningEvent): Boolean
}

/**
 * Dispatches high-priority local Android notifications on a dedicated notification channel
 * when phone battery drops below 20% while unplugged.
 */
class AndroidLowBatteryNotificationDispatcher(
    private val context: Context
) : LowBatteryNotificationDispatcher {

    companion object {
        const val CHANNEL_ID = "jarvis_low_battery_alerts"
        const val NOTIFICATION_ID = 20_020
    }

    init {
        createChannelIfNeeded()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.battery_alert_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.battery_alert_channel_description)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override fun dispatchLowBatteryAlert(event: LowBatteryWarningEvent): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return false
            }
        }

        return try {
            createChannelIfNeeded()
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("low_battery_alert", true)
                putExtra("battery_percentage", event.batteryPercentage)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = "JARVIS Low Battery Alert (${event.batteryPercentage}%)"
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(event.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(event.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

/**
 * Unified system status monitoring service tracking real-time phone battery percentage,
 * charging telemetry, power-save mode, and network connectivity state for the JARVIS HUD,
 * emitting proactive JARVIS 'low battery' warnings and system notifications when power drops below 20%.
 */
class SystemStatusMonitorService(
    private val context: Context,
    initialThreshold: Int = 20,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val notificationDispatcher: LowBatteryNotificationDispatcher =
        AndroidLowBatteryNotificationDispatcher(context.applicationContext),
    initialNotificationsEnabled: Boolean = true
) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

    private val _systemStatus = MutableStateFlow(
        DeviceSystemStatus(
            lowBatteryThreshold = initialThreshold.coerceIn(5, 50),
            lastUpdatedAt = timeProvider()
        )
    )
    val systemStatus: StateFlow<DeviceSystemStatus> = _systemStatus.asStateFlow()

    private val _activeLowBatteryWarning = MutableStateFlow<LowBatteryWarningEvent?>(null)
    val activeLowBatteryWarning: StateFlow<LowBatteryWarningEvent?> = _activeLowBatteryWarning.asStateFlow()

    private val _lastNotificationSentAt = MutableStateFlow<Long?>(null)
    val lastNotificationSentAt: StateFlow<Long?> = _lastNotificationSentAt.asStateFlow()

    private var previousBatteryLevel: Int = -1
    private var previousBatterySampleTime: Long = timeProvider()
    private var hasNotifiedLowBatteryForCycle: Boolean = false
    private var notificationsEnabled: Boolean = initialNotificationsEnabled
    private var currentLanguage: String = "en"

    var onLowBatteryWarning: ((LowBatteryWarningEvent) -> Unit)? = null

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> evaluateBatteryIntent(intent)
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val isPowerSave = powerManager?.isPowerSaveMode == true
                    _systemStatus.update {
                        it.copy(isPowerSaveMode = isPowerSave, lastUpdatedAt = timeProvider())
                    }
                }
            }
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshConnectivityFromSystem()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            updateFromCapabilities(networkCapabilities)
        }

        override fun onLost(network: Network) {
            refreshConnectivityFromSystem()
        }
    }

    init {
        registerReceiversAndCallbacks()
        refreshBatteryFromBatteryManager()
        refreshConnectivityFromSystem()
    }

    private fun registerReceiversAndCallbacks() {
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            val stickyBattery = context.registerReceiver(systemReceiver, filter)
            if (stickyBattery != null) {
                evaluateBatteryIntent(stickyBattery)
            }
            _systemStatus.update {
                it.copy(
                    isPowerSaveMode = powerManager?.isPowerSaveMode == true,
                    lastUpdatedAt = timeProvider()
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed registering battery/power receiver: ${e.message}")
        }

        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager?.registerNetworkCallback(request, networkCallback)
        } catch (e: Exception) {
            Log.e(TAG, "Failed registering connectivity callback: ${e.message}")
        }
    }

    fun setLanguage(language: String) {
        currentLanguage = language
    }

    fun setLowBatteryNotificationsEnabled(enabled: Boolean) {
        notificationsEnabled = enabled
        val active = _activeLowBatteryWarning.value
        val snapshot = _systemStatus.value
        if (enabled && active != null && !active.pushNotificationSent && snapshot.isLowBattery && !snapshot.isCharging) {
            val sent = notificationDispatcher.dispatchLowBatteryAlert(active)
            if (sent) {
                _lastNotificationSentAt.value = timeProvider()
                _activeLowBatteryWarning.value = active.copy(pushNotificationSent = true)
            }
        }
    }

    fun setLowBatteryThreshold(thresholdPercent: Int) {
        val clamped = thresholdPercent.coerceIn(5, 50)
        _systemStatus.update { current ->
            val isLow = current.batteryPercentage < clamped && !current.isCharging
            current.copy(
                lowBatteryThreshold = clamped,
                isLowBattery = isLow,
                lastUpdatedAt = timeProvider()
            )
        }
        val snapshot = _systemStatus.value
        evaluateLowBatteryTransition(snapshot.batteryPercentage, snapshot.isCharging)
    }

    /**
     * Queries the Android [BatteryManager] system service API directly
     * ([BatteryManager.BATTERY_PROPERTY_CAPACITY], [BatteryManager.BATTERY_PROPERTY_STATUS], and
     * [BatteryManager.isCharging]) and synchronizes with sticky [Intent.ACTION_BATTERY_CHANGED].
     */
    fun refreshBatteryFromBatteryManager(): Int {
        val bm = batteryManager
        val stickyIntent = try {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        if (stickyIntent != null) {
            evaluateBatteryIntent(stickyIntent)
            return _systemStatus.value.batteryPercentage
        }

        if (bm != null) {
            val capacity = try {
                bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            } catch (_: Exception) {
                Int.MIN_VALUE
            }
            val propStatus = try {
                bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
            } catch (_: Exception) {
                -1
            }
            val isChargingNow = try {
                bm.isCharging ||
                    propStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
                    propStatus == BatteryManager.BATTERY_STATUS_FULL
            } catch (_: Exception) {
                false
            }
            val chargingLabel = when {
                propStatus == BatteryManager.BATTERY_STATUS_FULL -> "Full"
                isChargingNow -> "Charging"
                else -> "Discharging"
            }

            if (capacity in 1..100 || (capacity == 0 && propStatus > 0)) {
                updateBatterySnapshot(
                    percentage = capacity,
                    isCharging = isChargingNow,
                    chargingSource = chargingLabel
                )
            }
        }
        return _systemStatus.value.batteryPercentage
    }

    fun evaluateBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val bmCapacity = try {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        } catch (_: Exception) {
            -1
        }
        val pct = when {
            level >= 0 && scale > 0 -> ((level * 100) / scale).coerceIn(0, 100)
            bmCapacity in 0..100 -> bmCapacity
            else -> _systemStatus.value.batteryPercentage
        }

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            plugged != 0 ||
            (status == -1 && batteryManager?.isCharging == true)

        val chargingSource = when {
            status == BatteryManager.BATTERY_STATUS_FULL -> "Full"
            plugged == BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            isCharging -> "Charging"
            else -> "Discharging"
        }

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 280)
        val tempC = tempTenths / 10f

        updateBatterySnapshot(
            percentage = pct,
            isCharging = isCharging,
            chargingSource = chargingSource,
            temperatureC = tempC
        )
    }

    fun updateBatterySnapshot(
        percentage: Int,
        isCharging: Boolean,
        chargingSource: String = if (isCharging) "Charging" else "Discharging",
        temperatureC: Float = _systemStatus.value.batteryTemperatureC
    ) {
        val clampedPct = percentage.coerceIn(0, 100)
        val now = timeProvider()
        val threshold = _systemStatus.value.lowBatteryThreshold
        val isLow = clampedPct < threshold && !isCharging

        var calculatedDrainRate: Double? = _systemStatus.value.drainRatePerHour
        if (previousBatteryLevel != -1 && previousBatteryLevel != clampedPct) {
            val delta = previousBatteryLevel - clampedPct
            val elapsedHours = (now - previousBatterySampleTime) / 3_600_000.0
            if (delta > 0 && elapsedHours > 0.0 && !isCharging) {
                calculatedDrainRate = delta / elapsedHours
            } else if (isCharging) {
                calculatedDrainRate = 0.0
            }
            previousBatteryLevel = clampedPct
            previousBatterySampleTime = now
        } else if (previousBatteryLevel == -1) {
            previousBatteryLevel = clampedPct
            previousBatterySampleTime = now
        }

        _systemStatus.update { current ->
            current.copy(
                batteryPercentage = clampedPct,
                isCharging = isCharging,
                chargingSource = chargingSource,
                batteryTemperatureC = temperatureC,
                isLowBattery = isLow,
                drainRatePerHour = calculatedDrainRate,
                lastUpdatedAt = now
            )
        }

        evaluateLowBatteryTransition(clampedPct, isCharging)
    }

    private fun evaluateLowBatteryTransition(percentage: Int, isCharging: Boolean) {
        val threshold = _systemStatus.value.lowBatteryThreshold
        val now = timeProvider()

        if (isCharging || percentage >= threshold + 3) {
            // Reset hysteresis once plugged in or charged comfortably above threshold
            hasNotifiedLowBatteryForCycle = false
            if (isCharging || percentage >= threshold) {
                _activeLowBatteryWarning.value = null
            }
            return
        }

        if (percentage < threshold && !isCharging && !hasNotifiedLowBatteryForCycle) {
            hasNotifiedLowBatteryForCycle = true
            val warningMsg = formatLowBatteryWarning(percentage, currentLanguage)
            val baseEvent = LowBatteryWarningEvent(
                batteryPercentage = percentage,
                threshold = threshold,
                message = warningMsg,
                triggeredAt = now
            )
            val pushSent = if (notificationsEnabled) {
                notificationDispatcher.dispatchLowBatteryAlert(baseEvent)
            } else {
                false
            }
            if (pushSent) {
                _lastNotificationSentAt.value = now
            }
            val event = baseEvent.copy(pushNotificationSent = pushSent)
            _activeLowBatteryWarning.value = event
            onLowBatteryWarning?.invoke(event)
        }
    }

    fun dismissLowBatteryWarning() {
        _activeLowBatteryWarning.value = null
    }

    fun refreshConnectivityFromSystem() {
        val cm = connectivityManager
        if (cm == null) {
            updateConnectivitySnapshot(ConnectivityType.OFFLINE, isOnline = false, isMetered = false)
            return
        }

        val activeNetwork = cm.activeNetwork
        val capabilities = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (capabilities == null) {
            updateConnectivitySnapshot(ConnectivityType.OFFLINE, isOnline = false, isMetered = false)
        } else {
            updateFromCapabilities(capabilities)
        }
    }

    private fun updateFromCapabilities(capabilities: NetworkCapabilities) {
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val type = when {
            !hasInternet -> ConnectivityType.OFFLINE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectivityType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectivityType.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectivityType.ETHERNET
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectivityType.VPN
            else -> ConnectivityType.OFFLINE
        }
        val isOnline = hasInternet && type != ConnectivityType.OFFLINE
        val isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

        updateConnectivitySnapshot(
            connectivityType = type,
            isOnline = isOnline,
            isMetered = isMetered
        )
    }

    fun updateConnectivitySnapshot(
        connectivityType: ConnectivityType,
        isOnline: Boolean,
        isMetered: Boolean = false
    ) {
        _systemStatus.update { current ->
            current.copy(
                connectivityType = if (isOnline) connectivityType else ConnectivityType.OFFLINE,
                isOnline = isOnline,
                isMetered = isMetered,
                lastUpdatedAt = timeProvider()
            )
        }
    }

    fun setPowerSaveModeManual(enabled: Boolean) {
        _systemStatus.update { current ->
            current.copy(
                isPowerSaveMode = enabled,
                lastUpdatedAt = timeProvider()
            )
        }
    }

    fun formatLowBatteryWarning(percentage: Int, language: String): String {
        return when (language) {
            "hi" -> "चेतावनी सर: बैटरी स्तर $percentage% पर है। कृपया चार्जर कनेक्ट करें या बैटरी सेवर सक्रिय करें।"
            "bn" -> "সতর্কতা স্যার: ব্যাটারি চার্জ $percentage% এ নেমে এসেছে। অনুগ্রহ করে চার্জার সংযোগ করুন বা ব্যাটারি সেভার চালু করুন।"
            else -> "Low battery warning, Sir: Power reserves are at $percentage%. Recommend connecting a charger or engaging Battery Saver."
        }
    }

    fun getStatusSummary(): String {
        val status = _systemStatus.value
        val tempText = String.format(Locale.US, "%.1f°C", status.batteryTemperatureC)
        return "Battery ${status.batteryPercentage}% (${status.chargingSource}, $tempText) | Network: ${status.connectivitySummary}"
    }

    fun cleanup() {
        try {
            context.unregisterReceiver(systemReceiver)
        } catch (_: Exception) {
        }
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
        }
    }
}
