package com.example.device

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "JarvisHapticManager"

/**
 * Tactile feedback profiles tailored for JARVIS voice recognition and system interactions.
 */
enum class JarvisHapticCue(
    val displayLabel: String,
    val timingsMs: LongArray,
    val amplitudes: IntArray,
    val predefinedEffectId: Int? = null
) {
    VOICE_LISTENING_START(
        displayLabel = "Voice Capture Ready",
        timingsMs = longArrayOf(0L, 18L),
        amplitudes = intArrayOf(0, 90),
        predefinedEffectId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else null
    ),
    WAKE_WORD_TRIGGERED(
        displayLabel = "Hey Jarvis Activated",
        timingsMs = longArrayOf(0L, 22L, 45L, 38L),
        amplitudes = intArrayOf(0, 140, 0, 210)
    ),
    VOICE_RECOGNIZED(
        displayLabel = "Voice Command Recognized",
        timingsMs = longArrayOf(0L, 20L, 38L, 30L),
        amplitudes = intArrayOf(0, 120, 0, 180)
    ),
    COMMAND_EXECUTED(
        displayLabel = "Command Executed",
        timingsMs = longArrayOf(0L, 32L),
        amplitudes = intArrayOf(0, 165),
        predefinedEffectId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_CLICK else null
    ),
    SYSTEM_INTERACTION(
        displayLabel = "System Action Cue",
        timingsMs = longArrayOf(0L, 16L),
        amplitudes = intArrayOf(0, 100),
        predefinedEffectId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else null
    ),
    BIOMETRIC_UNLOCK(
        displayLabel = "Biometric Vault Unlocked",
        timingsMs = longArrayOf(0L, 18L, 35L, 28L),
        amplitudes = intArrayOf(0, 115, 0, 190)
    ),
    ERROR_FEEDBACK(
        displayLabel = "Command Attention",
        timingsMs = longArrayOf(0L, 34L, 48L, 34L),
        amplitudes = intArrayOf(0, 150, 0, 150)
    )
}

/**
 * Hardware haptic feedback engine wrapping Android [VibratorManager] (API 31+) and [Vibrator]
 * so JARVIS emits subtle physical cues for voice recognition and system command execution.
 */
class JarvisHapticManager(private val context: Context) {

    @Volatile
    private var enabled: Boolean = true

    private val _lastCue = MutableStateFlow<JarvisHapticCue?>(null)
    val lastCue: StateFlow<JarvisHapticCue?> = _lastCue.asStateFlow()

    private val _totalCuesDispatched = MutableStateFlow(0)
    val totalCuesDispatched: StateFlow<Int> = _totalCuesDispatched.asStateFlow()

    private fun resolveVibrator(): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isEnabled(): Boolean = enabled

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
    }

    fun hasHardwareVibrator(): Boolean {
        return resolveVibrator()?.hasVibrator() == true
    }

    /**
     * Dispatches a subtle tactile cue if haptic feedback is enabled.
     * Returns true if hardware vibration was invoked.
     */
    fun perform(cue: JarvisHapticCue): Boolean {
        if (!enabled) return false

        _lastCue.value = cue
        _totalCuesDispatched.value = _totalCuesDispatched.value + 1

        val vibrator = resolveVibrator() ?: return false
        if (!vibrator.hasVibrator()) return false

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    cue.predefinedEffectId != null &&
                    cue.timingsMs.size <= 2
                ) {
                    VibrationEffect.createPredefined(cue.predefinedEffectId)
                } else if (cue.timingsMs.size <= 2) {
                    val duration = cue.timingsMs.last().coerceAtLeast(10L)
                    val amp = if (vibrator.hasAmplitudeControl()) {
                        cue.amplitudes.last().coerceIn(1, 255)
                    } else {
                        VibrationEffect.DEFAULT_AMPLITUDE
                    }
                    VibrationEffect.createOneShot(duration, amp)
                } else {
                    if (vibrator.hasAmplitudeControl()) {
                        VibrationEffect.createWaveform(cue.timingsMs, cue.amplitudes, -1)
                    } else {
                        VibrationEffect.createWaveform(cue.timingsMs, -1)
                    }
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(cue.timingsMs, -1)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to trigger haptic cue ${cue.name}: ${e.message}")
            false
        }
    }
}
