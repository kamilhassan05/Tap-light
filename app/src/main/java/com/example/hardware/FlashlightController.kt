package com.example.hardware

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.example.sensor.DetectorStateBus

class FlashlightController(context: Context) {

    private val cameraManager =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val torchCameraId: String? = findFlashCameraId()

    val hasFlashlight: Boolean
        get() = torchCameraId != null

    @Volatile
    private var currentTorchState: Boolean = DetectorStateBus.state.value.isTorchOn

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                currentTorchState = enabled
                DetectorStateBus.setTorchOn(enabled)
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == torchCameraId) {
                currentTorchState = false
                DetectorStateBus.setTorchOn(false)
            }
        }
    }

    private var callbackRegistered = false

    init {
        DetectorStateBus.setHasFlashlight(hasFlashlight)
    }

    fun registerCallback() {
        if (callbackRegistered || cameraManager == null || torchCameraId == null) return
        try {
            cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            callbackRegistered = true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register torch callback", e)
        }
    }

    fun unregisterCallback() {
        if (!callbackRegistered || cameraManager == null) return
        try {
            cameraManager.unregisterTorchCallback(torchCallback)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to unregister torch callback", e)
        } finally {
            callbackRegistered = false
        }
    }

    fun setTorch(enabled: Boolean): Boolean {
        val manager = cameraManager ?: return false
        val id = torchCameraId ?: return false
        return try {
            manager.setTorchMode(id, enabled)
            currentTorchState = enabled
            DetectorStateBus.setTorchOn(enabled)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set torch mode to $enabled", e)
            false
        }
    }

    fun toggleTorch(): Boolean {
        val target = !DetectorStateBus.state.value.isTorchOn
        setTorch(target)
        return target
    }

    private fun findFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            val ids = manager.cameraIdList
            // Prefer back-facing camera with flash
            ids.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error inspecting camera flash characteristics", e)
            null
        }
    }

    companion object {
        private const val TAG = "FlashlightController"
    }
}
