package com.example.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import com.example.data.model.VivoDeviceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "VivoDeviceManager"

class VivoDeviceManager(
    private val context: Context,
    intentLauncher: ((Intent) -> Boolean)? = null,
    private val mediaKeyHandler: ((KeyEvent) -> Unit)? = null
) {

    val systemIntentHandler = SystemIntentHandler(context, intentLauncher)
    val recentIntentExecutions: StateFlow<List<SystemIntentExecution>> = systemIntentHandler.recentExecutions

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var cameraIdWithFlash: String? = null

    private val _deviceStatus = MutableStateFlow(
        VivoDeviceStatus(
            manufacturer = Build.MANUFACTURER,
            modelName = Build.MODEL,
            isVivoDevice = Build.MANUFACTURER.contains("vivo", ignoreCase = true)
        )
    )
    val deviceStatus: StateFlow<VivoDeviceStatus> = _deviceStatus.asStateFlow()

    private val _mediaPlaybackState = MutableStateFlow(MediaPlaybackState())
    val mediaPlaybackState: StateFlow<MediaPlaybackState> = _mediaPlaybackState.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            super.onTorchModeChanged(cameraId, enabled)
            if (cameraId == cameraIdWithFlash) {
                _deviceStatus.value = _deviceStatus.value.copy(isTorchOn = enabled)
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            intent?.let { updateBatteryStatus(it) }
        }
    }

    init {
        findCameraWithFlash()
        registerTorchCallback()
        registerBatteryReceiver()
        updateAudioStatus()
    }

    private fun findCameraWithFlash() {
        try {
            cameraManager?.cameraIdList?.forEach { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val hasFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraIdWithFlash = id
                    return
                } else if (hasFlash && cameraIdWithFlash == null) {
                    cameraIdWithFlash = id
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error finding camera with flash: ${e.message}")
        }
    }

    private fun registerTorchCallback() {
        try {
            cameraManager?.registerTorchCallback(torchCallback, null)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering torch callback: ${e.message}")
        }
    }

    private fun registerBatteryReceiver() {
        try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val intent = context.registerReceiver(batteryReceiver, filter)
            if (intent != null) {
                updateBatteryStatus(intent)
            } else {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                if (cap in 1..100) {
                    _deviceStatus.value = _deviceStatus.value.copy(
                        batteryLevel = cap,
                        isCharging = bm?.isCharging == true
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error registering battery receiver: ${e.message}")
        }
    }

    private fun updateBatteryStatus(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val bmCap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        val batteryPct = when {
            level >= 0 && scale > 0 -> (level * 100 / scale).coerceIn(0, 100)
            bmCap in 0..100 -> bmCap
            else -> _deviceStatus.value.batteryLevel
        }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            (status == -1 && bm?.isCharging == true)

        _deviceStatus.value = _deviceStatus.value.copy(
            batteryLevel = batteryPct,
            isCharging = isCharging
        )
    }

    fun updateAudioStatus() {
        audioManager?.let { am ->
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val streamMuted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                try {
                    am.isStreamMute(AudioManager.STREAM_MUSIC)
                } catch (_: Exception) {
                    false
                }
            } else {
                false
            }
            val isMuted = current == 0 || streamMuted
            val musicActive = try {
                am.isMusicActive
            } catch (_: Exception) {
                _mediaPlaybackState.value.isPlaying
            }
            _deviceStatus.value = _deviceStatus.value.copy(
                currentVolume = if (streamMuted) 0 else current,
                maxVolume = max,
                isMuted = isMuted
            )
            _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
                isPlaying = musicActive || _mediaPlaybackState.value.isPlaying,
                currentVolume = if (streamMuted) 0 else current,
                maxVolume = max,
                isMuted = isMuted
            )
        }
    }

    // --- Device Actions ---

    fun toggleFlashlight(turnOn: Boolean): String {
        val camId = cameraIdWithFlash
        if (camId == null) {
            return "Torch/Flashlight hardware is unavailable on this device."
        }
        return try {
            cameraManager?.setTorchMode(camId, turnOn)
            _deviceStatus.value = _deviceStatus.value.copy(isTorchOn = turnOn)
            if (turnOn) "Flashlight turned ON" else "Flashlight turned OFF"
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException toggling torch: ${e.message}")
            "Failed to access flashlight: Camera in use"
        } catch (e: Exception) {
            Log.e(TAG, "Error toggling torch: ${e.message}")
            "Flashlight toggle error: ${e.message}"
        }
    }

    fun setVolume(direction: VolumeDirection): String {
        return try {
            val am = audioManager ?: return "Audio system unavailable"
            when (direction) {
                VolumeDirection.UP -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                }
                VolumeDirection.DOWN -> {
                    am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                }
                VolumeDirection.MUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                    } else {
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                    }
                }
                VolumeDirection.UNMUTE -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                    } else {
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2, AudioManager.FLAG_SHOW_UI)
                    }
                }
            }
            updateAudioStatus()
            "Media volume adjusted: ${_deviceStatus.value.currentVolume}/${_deviceStatus.value.maxVolume}"
        } catch (e: Exception) {
            "Volume adjustment failed: ${e.message}"
        }
    }

    fun setMediaVolumeExact(level: Int): String {
        return try {
            val am = audioManager ?: return "Audio system unavailable"
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val clamped = level.coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, AudioManager.FLAG_SHOW_UI)
            updateAudioStatus()
            _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
                lastAction = "Volume $clamped/$max"
            )
            "Media volume set to $clamped/$max"
        } catch (e: Exception) {
            "Volume update failed: ${e.message}"
        }
    }

    fun setVolumePercent(percent: Int): String {
        return try {
            val am = audioManager ?: return "Audio system unavailable"
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val clampedPct = percent.coerceIn(0, 100)
            val targetLevel = kotlin.math.round((clampedPct / 100.0) * max).toInt().coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, targetLevel, AudioManager.FLAG_SHOW_UI)
            updateAudioStatus()
            _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
                lastAction = "Volume $clampedPct% ($targetLevel/$max)"
            )
            "Media volume set to $clampedPct% ($targetLevel/$max)"
        } catch (e: Exception) {
            "Volume update failed: ${e.message}"
        }
    }

    fun toggleMediaPlayPause(): String {
        val nextPlaying = !_mediaPlaybackState.value.isPlaying
        val result = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, if (nextPlaying) "Playing" else "Paused")
        val actualPlaying = try {
            audioManager?.isMusicActive ?: nextPlaying
        } catch (_: Exception) {
            nextPlaying
        }
        _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
            isPlaying = if (mediaKeyHandler != null) nextPlaying else (actualPlaying || nextPlaying),
            lastAction = if (nextPlaying) "Play / Pause toggled (Active)" else "Play / Pause toggled"
        )
        return result
    }

    fun skipNextTrack(): String {
        val result = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, "Skipped Next")
        _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
            isPlaying = true,
            lastAction = "Next Track / Episode"
        )
        return result
    }

    fun skipPreviousTrack(): String {
        val result = dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS, "Skipped Previous")
        _mediaPlaybackState.value = _mediaPlaybackState.value.copy(
            isPlaying = true,
            lastAction = "Previous Track / Episode"
        )
        return result
    }

    private fun dispatchMediaKey(keyCode: Int, label: String): String {
        return try {
            val now = SystemClock.uptimeMillis()
            val downEvent = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
            val upEvent = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
            if (mediaKeyHandler != null) {
                mediaKeyHandler.invoke(downEvent)
                mediaKeyHandler.invoke(upEvent)
            } else {
                val am = audioManager ?: return "Audio system unavailable"
                am.dispatchMediaKeyEvent(downEvent)
                am.dispatchMediaKeyEvent(upEvent)
            }
            updateAudioStatus()
            "Media control: $label"
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dispatch media key $keyCode: ${e.message}")
            "Media control failed: ${e.message}"
        }
    }

    fun vibratePhone(durationMs: Long = 400L): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
            "Haptic vibration pulse activated"
        } catch (e: Exception) {
            "Vibration failed: ${e.message}"
        }
    }

    fun openApp(targetApp: KnownApp): String {
        return systemIntentHandler.openKnownApp(targetApp).message
    }

    fun launchAppByVoice(appName: String, language: String = "en"): SystemIntentExecution {
        return systemIntentHandler.launchAppByName(appName, language)
    }

    fun openSystemSetting(settingType: SettingType): String {
        return systemIntentHandler.openSystemSetting(settingType).message
    }

    fun toggleWifiPanel(turnOnHint: Boolean? = null, language: String = "en"): String {
        return systemIntentHandler.openSystemPanel(SystemPanelType.WIFI, turnOnHint, language).message
    }

    fun openVolumePanel(language: String = "en"): String {
        return systemIntentHandler.openSystemPanel(SystemPanelType.VOLUME, null, language).message
    }

    fun openInternetPanel(language: String = "en"): String {
        return systemIntentHandler.openSystemPanel(SystemPanelType.INTERNET, null, language).message
    }

    fun setAlarmIntent(hour24: Int, minute: Int, label: String = "JARVIS Alarm"): String {
        return systemIntentHandler.setAlarm(hour24, minute, label).message
    }

    fun setTimerIntent(minutes: Int = 5, label: String = "JARVIS Timer"): String {
        val seconds = (minutes.coerceIn(1, 1440)) * 60
        return systemIntentHandler.setTimer(seconds = seconds, label = label, skipUi = false).message
    }

    fun makeQuickCall(phoneNumber: String, contactName: String? = null): String {
        val cleanNumber = phoneNumber.trim().filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (cleanNumber.isBlank()) {
            return "Unable to dial: phone number is empty."
        }
        return systemIntentHandler.initiateDialer(cleanNumber, contactName).message
    }

    fun sendMessage(phoneNumber: String, message: String = "", contactName: String? = null): String {
        val cleanNumber = phoneNumber.trim().filter { it.isDigit() || it == '+' }
        if (cleanNumber.isBlank()) {
            return "Unable to send message: phone number is empty."
        }
        return systemIntentHandler.initiateSmsComposer(cleanNumber, message, contactName).message
    }

    fun getDiagnosticSummary(): String {
        val status = _deviceStatus.value
        val vivoTag = if (status.isVivoDevice) "Vivo Device Detected" else "Android Device"
        return "[$vivoTag] Model: ${status.modelName} | Battery: ${status.batteryLevel}% (${if (status.isCharging) "Charging" else "Discharging"}) | Volume: ${status.currentVolume}/${status.maxVolume} | Flashlight: ${if (status.isTorchOn) "ON" else "OFF"}"
    }

    fun cleanup() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (e: Exception) {
            // Ignored on cleanup
        }
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (e: Exception) {
            // Ignored on cleanup
        }
    }
}

enum class VolumeDirection {
    UP, DOWN, MUTE, UNMUTE
}

enum class KnownApp(val displayName: String) {
    WHATSAPP("WhatsApp"),
    YOUTUBE("YouTube"),
    CAMERA("Camera"),
    SETTINGS("Settings"),
    DIALER("Phone"),
    CHROME("Browser"),
    MAPS("Maps"),
    GMAIL("Gmail"),
    CALCULATOR("Calculator"),
    CALENDAR("Calendar")
}

enum class SettingType(val displayName: String) {
    WIFI("Wi-Fi"),
    BLUETOOTH("Bluetooth"),
    DISPLAY("Display"),
    SOUND("Sound"),
    BATTERY("Battery"),
    LOCATION("Location"),
    AIRPLANE("Airplane Mode"),
    SECURITY("Security"),
    APPS("Apps")
}

data class MediaPlaybackState(
    val isPlaying: Boolean = false,
    val lastAction: String = "Media Deck Standby",
    val currentVolume: Int = 5,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false
)
