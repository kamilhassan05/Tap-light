package com.example.sensor

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DetectorRuntimeState(
    val isServiceRunning: Boolean = false,
    val isTorchOn: Boolean = false,
    val hasFlashlight: Boolean = true,
    val posture: SurfacePosture = SurfacePosture.UNKNOWN,
    val isListeningActive: Boolean = false,
    val latestImpulse: Float = 0f,
    val recentPeakImpulse: Float = 0f,
    val currentThreshold: Float = KnockDspEngine.thresholdForSensitivity(0.60f),
    val waveSamples: List<Float> = List(WAVEFORM_SAMPLE_COUNT) { 0f },
    val lastSingleKnockTimestampMs: Long = 0L,
    val lastDoubleKnockTimestampMs: Long = 0L,
    val doubleKnockCount: Int = 0,
    val isForegroundPreviewActive: Boolean = false,
) {
    companion object {
        const val WAVEFORM_SAMPLE_COUNT = 48
    }
}

/**
 * Process-wide reactive telemetry bus connecting the background KnockDetectorService,
 * hardware FlashlightController, and the Compose ViewModel.
 */
object DetectorStateBus {
    private val _state = MutableStateFlow(DetectorRuntimeState())
    val state: StateFlow<DetectorRuntimeState> = _state.asStateFlow()

    private val waveformBuffer = ArrayDeque<Float>(DetectorRuntimeState.WAVEFORM_SAMPLE_COUNT)

    init {
        repeat(DetectorRuntimeState.WAVEFORM_SAMPLE_COUNT) {
            waveformBuffer.addLast(0f)
        }
    }

    fun setServiceRunning(running: Boolean) {
        _state.update { current ->
            current.copy(
                isServiceRunning = running,
                posture = if (!running && !current.isForegroundPreviewActive) {
                    SurfacePosture.UNKNOWN
                } else {
                    current.posture
                },
                isListeningActive = if (!running && !current.isForegroundPreviewActive) {
                    false
                } else {
                    current.isListeningActive
                },
            )
        }
    }

    fun setForegroundPreviewActive(active: Boolean) {
        _state.update { current ->
            current.copy(
                isForegroundPreviewActive = active,
                posture = if (!active && !current.isServiceRunning) {
                    SurfacePosture.UNKNOWN
                } else {
                    current.posture
                },
                isListeningActive = if (!active && !current.isServiceRunning) {
                    false
                } else {
                    current.isListeningActive
                },
            )
        }
    }

    fun setHasFlashlight(available: Boolean) {
        _state.update { it.copy(hasFlashlight = available) }
    }

    fun setTorchOn(on: Boolean) {
        _state.update { it.copy(isTorchOn = on) }
    }

    fun updateThresholdPreview(threshold: Float) {
        _state.update { it.copy(currentThreshold = threshold) }
    }

    @Synchronized
    fun publishDspResult(result: KnockProcessResult, eventTimeMs: Long) {
        if (waveformBuffer.size >= DetectorRuntimeState.WAVEFORM_SAMPLE_COUNT) {
            waveformBuffer.removeFirst()
        }
        waveformBuffer.addLast(result.verticalImpulse)
        val snapshot = waveformBuffer.toList()

        _state.update { current ->
            val nextPeak = if (result.verticalImpulse >= current.recentPeakImpulse) {
                result.verticalImpulse
            } else {
                (current.recentPeakImpulse * 0.96f).coerceAtLeast(result.verticalImpulse)
            }
            current.copy(
                posture = result.posture,
                isListeningActive = result.isListeningActive,
                latestImpulse = result.verticalImpulse,
                recentPeakImpulse = nextPeak,
                currentThreshold = result.threshold,
                waveSamples = snapshot,
                lastSingleKnockTimestampMs = if (result.singleKnockDetected) {
                    eventTimeMs
                } else {
                    current.lastSingleKnockTimestampMs
                },
                lastDoubleKnockTimestampMs = if (result.doubleKnockDetected) {
                    eventTimeMs
                } else {
                    current.lastDoubleKnockTimestampMs
                },
                doubleKnockCount = if (result.doubleKnockDetected) {
                    current.doubleKnockCount + 1
                } else {
                    current.doubleKnockCount
                },
            )
        }
    }

    @Synchronized
    fun resetWaveform() {
        waveformBuffer.clear()
        repeat(DetectorRuntimeState.WAVEFORM_SAMPLE_COUNT) {
            waveformBuffer.addLast(0f)
        }
        _state.update {
            it.copy(
                latestImpulse = 0f,
                waveSamples = waveformBuffer.toList(),
            )
        }
    }
}
