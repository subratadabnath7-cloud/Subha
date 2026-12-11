package com.example.device

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "PomodoroTimerManager"

class PomodoroTimerManager(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val scope = CoroutineScope(Dispatchers.Default)
    private var timerJob: Job? = null

    private val _totalSeconds = MutableStateFlow(25 * 60)
    val totalSeconds: StateFlow<Int> = _totalSeconds.asStateFlow()

    private val _secondsRemaining = MutableStateFlow(25 * 60)
    val secondsRemaining: StateFlow<Int> = _secondsRemaining.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isNotificationSilenced = MutableStateFlow(false)
    val isNotificationSilenced: StateFlow<Boolean> = _isNotificationSilenced.asStateFlow()

    private var originalRingerMode: Int = AudioManager.RINGER_MODE_NORMAL
    var onSessionCompleted: (() -> Unit)? = null

    fun startFocusSession(minutes: Int) {
        timerJob?.cancel()
        val durationSec = (if (minutes > 0) minutes else 25) * 60
        _totalSeconds.value = durationSec
        _secondsRemaining.value = durationSec
        _isRunning.value = true

        silenceNotifications()

        timerJob = scope.launch {
            while (isActive && _secondsRemaining.value > 0) {
                delay(1000L)
                if (_isRunning.value) {
                    _secondsRemaining.value -= 1
                }
            }
            if (_secondsRemaining.value <= 0) {
                _isRunning.value = false
                restoreNotifications()
                onSessionCompleted?.invoke()
            }
        }
    }

    fun pause() {
        _isRunning.value = false
    }

    fun resume() {
        if (_secondsRemaining.value > 0) {
            _isRunning.value = true
        }
    }

    fun stop() {
        timerJob?.cancel()
        timerJob = null
        _isRunning.value = false
        _secondsRemaining.value = _totalSeconds.value
        restoreNotifications()
    }

    private fun silenceNotifications() {
        try {
            audioManager?.let { am ->
                originalRingerMode = am.ringerMode
                am.ringerMode = AudioManager.RINGER_MODE_SILENT
                _isNotificationSilenced.value = true
                Log.d(TAG, "Audio notifications silenced for Pomodoro focus mode")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not silence ringer mode: ${e.message}")
        }
    }

    private fun restoreNotifications() {
        try {
            if (_isNotificationSilenced.value) {
                audioManager?.let { am ->
                    am.ringerMode = originalRingerMode
                    _isNotificationSilenced.value = false
                    Log.d(TAG, "Audio notifications restored after Pomodoro focus session")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not restore ringer mode: ${e.message}")
        }
    }

    fun getFormattedTime(): String {
        val totalSec = _secondsRemaining.value
        val min = totalSec / 60
        val sec = totalSec % 60
        return String.format("%02d:%02d", min, sec)
    }

    fun getProgress(): Float {
        val total = _totalSeconds.value
        if (total <= 0) return 0f
        val elapsed = total - _secondsRemaining.value
        return (elapsed.toFloat() / total).coerceIn(0f, 1f)
    }
}
