package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import kotlin.math.max

/**
 * Adaptive low-power accelerometer listener that feeds [KnockDspEngine] on a dedicated
 * background HandlerThread.
 *
 * Uses hardware sensor FIFO batching (`maxReportLatencyUs`) with exact per-event hardware
 * timestamps (`event.timestamp`) so narrow desk knock peaks are never lost or compressed
 * when delivered in a batch. Automatically drops to 5 Hz polling when tilted/held.
 */
class AccelerometerMonitor(
    context: Context,
    private val onDoubleKnock: () -> Unit,
    private val onPostureOrTorchStateRefresh: (SurfacePosture, Boolean) -> Unit = { _, _ -> },
) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val dspEngine = KnockDspEngine()

    private var handlerThread: HandlerThread? = null
    private var sensorHandler: Handler? = null

    @Volatile
    private var sensitivity: Float = 0.60f

    @Volatile
    private var allowFaceDown: Boolean = true

    @Volatile
    private var isRegistered = false

    @Volatile
    private var isLowPowerIdleRate = false

    private var tiltedSinceMs = 0L
    private var lastReportedPosture: SurfacePosture = SurfacePosture.UNKNOWN
    private var lastReportedListening: Boolean = false
    private var lastUiWavePublishMs = 0L
    private var maxImpulseSinceLastUiPublish = 0f

    val hasAccelerometer: Boolean
        get() = accelerometer != null

    fun updateSettings(sensitivity: Float, allowFaceDown: Boolean) {
        this.sensitivity = sensitivity.coerceIn(0f, 1f)
        this.allowFaceDown = allowFaceDown
        DetectorStateBus.updateThresholdPreview(
            KnockDspEngine.thresholdForSensitivity(this.sensitivity)
        )
    }

    fun start() {
        val manager = sensorManager ?: return
        val sensor = accelerometer ?: return
        if (isRegistered) return

        dspEngine.reset()
        tiltedSinceMs = 0L
        isLowPowerIdleRate = false
        lastReportedPosture = SurfacePosture.UNKNOWN
        lastReportedListening = false
        lastUiWavePublishMs = 0L
        maxImpulseSinceLastUiPublish = 0f

        val thread = HandlerThread("TapLightSensorThread").apply { start() }
        val handler = Handler(thread.looper)
        handlerThread = thread
        sensorHandler = handler

        registerWithRate(manager, sensor, handler, lowPowerIdle = false)
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
        handlerThread?.quitSafely()
        handlerThread = null
        sensorHandler = null
        dspEngine.reset()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER || event.values.size < 3) return

        // Use hardware event timestamp (ms) so FIFO-batched samples retain accurate inter-sample spacing
        val sampleTimeMs = event.timestamp / 1_000_000L
        val wallClockMs = SystemClock.elapsedRealtime()

        val result = dspEngine.processSample(
            x = event.values[0],
            y = event.values[1],
            z = event.values[2],
            timestampMs = sampleTimeMs,
            sensitivity = sensitivity,
            allowFaceDown = allowFaceDown,
        )

        maxImpulseSinceLastUiPublish = max(maxImpulseSinceLastUiPublish, result.verticalImpulse)

        // Adaptive battery saving: drop to 5 Hz posture check if tilted/held > 2s
        if (!result.isListeningActive) {
            if (tiltedSinceMs == 0L) {
                tiltedSinceMs = wallClockMs
            } else if (!isLowPowerIdleRate && wallClockMs - tiltedSinceMs >= TILT_STANDBY_DELAY_MS) {
                switchSamplingRate(lowPowerIdle = true)
            }
        } else {
            tiltedSinceMs = 0L
            if (isLowPowerIdleRate) {
                switchSamplingRate(lowPowerIdle = false)
            }
        }

        // Publish peak impulse over the UI window so brief knock spikes always appear clearly on screen
        if (result.doubleKnockDetected ||
            result.singleKnockDetected ||
            result.posture != lastReportedPosture ||
            wallClockMs - lastUiWavePublishMs >= UI_WAVE_PUBLISH_INTERVAL_MS
        ) {
            lastUiWavePublishMs = wallClockMs
            val publishedResult = result.copy(verticalImpulse = maxImpulseSinceLastUiPublish)
            maxImpulseSinceLastUiPublish = 0f
            DetectorStateBus.publishDspResult(publishedResult, wallClockMs)
        }

        if (result.posture != lastReportedPosture ||
            result.isListeningActive != lastReportedListening
        ) {
            lastReportedPosture = result.posture
            lastReportedListening = result.isListeningActive
            onPostureOrTorchStateRefresh(result.posture, result.isListeningActive)
        }

        if (result.doubleKnockDetected) {
            onDoubleKnock()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    private fun switchSamplingRate(lowPowerIdle: Boolean) {
        val manager = sensorManager ?: return
        val sensor = accelerometer ?: return
        val handler = sensorHandler ?: return
        if (!isRegistered || isLowPowerIdleRate == lowPowerIdle) return

        manager.unregisterListener(this)
        registerWithRate(manager, sensor, handler, lowPowerIdle)
    }

    private fun registerWithRate(
        manager: SensorManager,
        sensor: Sensor,
        handler: Handler,
        lowPowerIdle: Boolean,
    ) {
        val samplingPeriodUs = if (lowPowerIdle) IDLE_SAMPLING_US else ACTIVE_SAMPLING_US
        val batchLatencyUs = if (lowPowerIdle) IDLE_BATCH_LATENCY_US else ACTIVE_BATCH_LATENCY_US
        isLowPowerIdleRate = lowPowerIdle
        manager.registerListener(this, sensor, samplingPeriodUs, batchLatencyUs, handler)
    }

    companion object {
        private const val ACTIVE_SAMPLING_US = 5_000        // 200 Hz active desk knock capture
        private const val ACTIVE_BATCH_LATENCY_US = 60_000 // 60 ms hardware FIFO batching
        private const val IDLE_SAMPLING_US = 200_000       // 5 Hz tilted/pocket posture poll
        private const val IDLE_BATCH_LATENCY_US = 400_000  // 400 ms batching while tilted
        private const val TILT_STANDBY_DELAY_MS = 2_000L
        private const val UI_WAVE_PUBLISH_INTERVAL_MS = 40L
    }
}
