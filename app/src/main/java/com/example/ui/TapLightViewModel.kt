package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.data.TapLightSettings
import com.example.hardware.FlashlightController
import com.example.hardware.HapticController
import com.example.sensor.AccelerometerMonitor
import com.example.sensor.DetectorRuntimeState
import com.example.sensor.DetectorStateBus
import com.example.sensor.KnockDspEngine
import com.example.service.KnockDetectorService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TapLightUiState(
    val settings: TapLightSettings = TapLightSettings(),
    val runtime: DetectorRuntimeState = DetectorRuntimeState(),
    val hasAccelerometer: Boolean = true,
) {
    val thresholdMps2: Float
        get() = KnockDspEngine.thresholdForSensitivity(settings.sensitivity)
}

class TapLightViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val flashlightController = FlashlightController(appContext)
    private val hapticController = HapticController(appContext)

    private var isUiVisible = false
    private var latestSettings = TapLightSettings()

    private val foregroundPreviewMonitor = AccelerometerMonitor(
        context = appContext,
        onDoubleKnock = {
            val newState = flashlightController.toggleTorch()
            if (latestSettings.hapticEnabled) {
                hapticController.vibrateTorchChanged(newState)
            }
        },
    )

    val uiState: StateFlow<TapLightUiState> = combine(
        settingsRepository.settingsFlow,
        DetectorStateBus.state,
    ) { settings, runtime ->
        latestSettings = settings
        foregroundPreviewMonitor.updateSettings(
            sensitivity = settings.sensitivity,
            allowFaceDown = settings.allowFaceDown,
        )
        syncPreviewListener(isServiceRunning = runtime.isServiceRunning)
        TapLightUiState(
            settings = settings,
            runtime = runtime,
            hasAccelerometer = foregroundPreviewMonitor.hasAccelerometer,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TapLightUiState(),
    )

    init {
        flashlightController.registerCallback()
    }

    fun onUiStarted() {
        isUiVisible = true
        flashlightController.registerCallback()
        syncPreviewListener(isServiceRunning = DetectorStateBus.state.value.isServiceRunning)
    }

    fun onUiStopped() {
        isUiVisible = false
        stopForegroundPreview()
        if (!DetectorStateBus.state.value.isServiceRunning) {
            flashlightController.unregisterCallback()
        }
    }

    fun toggleTorch() {
        val newState = flashlightController.toggleTorch()
        if (latestSettings.hapticEnabled) {
            hapticController.vibrateTorchChanged(newState)
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setServiceEnabled(enabled)
            if (enabled) {
                stopForegroundPreview()
                val intent = Intent(appContext, KnockDetectorService::class.java).apply {
                    action = KnockDetectorService.ACTION_START
                }
                ContextCompat.startForegroundService(appContext, intent)
            } else {
                val intent = Intent(appContext, KnockDetectorService::class.java).apply {
                    action = KnockDetectorService.ACTION_STOP
                }
                appContext.startService(intent)
                syncPreviewListener(isServiceRunning = false)
            }
        }
    }

    fun setSensitivity(value: Float) {
        viewModelScope.launch {
            settingsRepository.setSensitivity(value)
        }
    }

    fun setHapticEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHapticEnabled(enabled)
        }
    }

    fun setAllowFaceDown(allowed: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAllowFaceDown(allowed)
        }
    }

    private fun syncPreviewListener(isServiceRunning: Boolean) {
        if (isUiVisible && !isServiceRunning) {
            if (!DetectorStateBus.state.value.isForegroundPreviewActive) {
                DetectorStateBus.setForegroundPreviewActive(true)
                foregroundPreviewMonitor.start()
            }
        } else if (DetectorStateBus.state.value.isForegroundPreviewActive) {
            stopForegroundPreview()
        }
    }

    private fun stopForegroundPreview() {
        if (DetectorStateBus.state.value.isForegroundPreviewActive) {
            foregroundPreviewMonitor.stop()
            DetectorStateBus.setForegroundPreviewActive(false)
        }
    }

    override fun onCleared() {
        stopForegroundPreview()
        if (!DetectorStateBus.state.value.isServiceRunning) {
            flashlightController.unregisterCallback()
        }
        super.onCleared()
    }
}
