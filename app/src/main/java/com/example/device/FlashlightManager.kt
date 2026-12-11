package com.example.device

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "FlashlightManager"

class FlashlightManager(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var cameraIdWithFlash: String? = null

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            super.onTorchModeChanged(cameraId, enabled)
            if (cameraId == cameraIdWithFlash) {
                _isFlashlightOn.value = enabled
                Log.d(TAG, "Flashlight hardware state changed: $enabled")
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            super.onTorchModeUnavailable(cameraId)
            if (cameraId == cameraIdWithFlash) {
                Log.w(TAG, "Flashlight hardware unavailable on camera: $cameraId")
            }
        }
    }

    init {
        detectFlashCamera()
        registerCallback()
    }

    private fun detectFlashCamera() {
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
            Log.e(TAG, "Error detecting camera flash: ${e.message}")
        }
    }

    private fun registerCallback() {
        try {
            cameraManager?.registerTorchCallback(torchCallback, null)
        } catch (e: Exception) {
            Log.e(TAG, "Error registering torch callback: ${e.message}")
        }
    }

    fun isAvailable(): Boolean = cameraIdWithFlash != null

    fun setTorchMode(enabled: Boolean): Pair<Boolean, String> {
        val camId = cameraIdWithFlash
            ?: return Pair(false, "Flashlight hardware not available on this device")

        return try {
            cameraManager?.setTorchMode(camId, enabled)
            _isFlashlightOn.value = enabled
            val message = if (enabled) "Flashlight turned ON" else "Flashlight turned OFF"
            Pair(true, message)
        } catch (e: CameraAccessException) {
            Log.e(TAG, "CameraAccessException: ${e.message}")
            Pair(false, "Camera is busy or torch unavailable: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Exception: ${e.message}")
            Pair(false, "Flashlight error: ${e.message}")
        }
    }

    fun toggle(): Pair<Boolean, String> {
        return setTorchMode(!_isFlashlightOn.value)
    }

    fun cleanup() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {}
    }
}
