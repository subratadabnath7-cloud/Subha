package com.example.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "BatteryDrainMonitor"

class BatteryDrainMonitor(private val context: Context) {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    private val _isBatterySaverActive = MutableStateFlow(false)
    val isBatterySaverActive: StateFlow<Boolean> = _isBatterySaverActive.asStateFlow()

    private val _isLowBatteryWarning = MutableStateFlow(false)
    val isLowBatteryWarning: StateFlow<Boolean> = _isLowBatteryWarning.asStateFlow()

    private val _currentLevel = MutableStateFlow(100)
    val currentLevel: StateFlow<Int> = _currentLevel.asStateFlow()

    private val _drainPatternDescription = MutableStateFlow("Nominal consumption (Stark Arc Reactor efficiency 99.4%)")
    val drainPatternDescription: StateFlow<String> = _drainPatternDescription.asStateFlow()

    private var previousLevel: Int = -1
    private var lastRecordedTime: Long = System.currentTimeMillis()

    var onBatterySaverTriggered: ((Int) -> Unit)? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val action = intent.action
            if (action == Intent.ACTION_BATTERY_CHANGED) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
                evaluateBatteryLevel(pct)
            } else if (action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                val isPowerSave = powerManager?.isPowerSaveMode == true
                _isBatterySaverActive.value = isPowerSave
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        try {
            val sticky = context.registerReceiver(receiver, filter)
            sticky?.let { intent ->
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else 100
                evaluateBatteryLevel(pct)
            }
            _isBatterySaverActive.value = powerManager?.isPowerSaveMode == true
        } catch (e: Exception) {
            Log.e(TAG, "Failed registering battery drain receiver: ${e.message}")
        }
    }

    private fun evaluateBatteryLevel(pct: Int) {
        _currentLevel.value = pct
        val now = System.currentTimeMillis()
        if (previousLevel != -1 && previousLevel != pct) {
            val diff = previousLevel - pct
            val timeDiffMinutes = (now - lastRecordedTime) / 60000.0
            if (diff > 0 && timeDiffMinutes > 0) {
                val drainRate = diff / timeDiffMinutes
                _drainPatternDescription.value = "Drain rate: ${String.format("%.2f", drainRate * 60)}%/hr"
            }
            previousLevel = pct
            lastRecordedTime = now
        } else if (previousLevel == -1) {
            previousLevel = pct
        }

        // Automatic Battery Saver trigger when level drops below 20%
        if (pct < 20) {
            _isLowBatteryWarning.value = true
            if (!_isBatterySaverActive.value) {
                _isBatterySaverActive.value = true
                Log.w(TAG, "Battery level ($pct%) dropped below 20%. Triggering JARVIS Battery Saver protocol.")
                onBatterySaverTriggered?.invoke(pct)
            }
        } else {
            _isLowBatteryWarning.value = false
            if (_isBatterySaverActive.value && powerManager?.isPowerSaveMode != true) {
                _isBatterySaverActive.value = false
            }
        }
    }

    fun toggleBatterySaverManual(active: Boolean) {
        _isBatterySaverActive.value = active
    }

    fun cleanup() {
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {}
    }
}
