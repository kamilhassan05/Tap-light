package com.example.sensor

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

enum class SurfacePosture {
    FLAT_FACE_UP,
    FLAT_FACE_DOWN,
    TILTED_INACTIVE,
    UNKNOWN,
}

data class KnockProcessResult(
    val posture: SurfacePosture,
    val isListeningActive: Boolean,
    val verticalImpulse: Float,
    val threshold: Float,
    val singleKnockDetected: Boolean,
    val doubleKnockDetected: Boolean,
)

/**
 * Pure Kotlin accelerometer DSP + state machine for desk double-knock detection.
 *
 * Isolates dynamic impact spikes from steady gravity using a slow low-pass gravity
 * estimator, enforces flat-surface orientation gating with placement settle hysteresis,
 * rejects pure horizontal sliding, and matches two crisp knocks separated by a brief
 * quiet gap.
 */
class KnockDspEngine {

    private enum class State {
        IDLE,
        FIRST_RINGDOWN,
        AWAITING_SECOND_KNOCK,
        COOLDOWN,
    }

    private var gravityInitialized = false
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f

    private var state = State.IDLE
    private var firstKnockMs = 0L
    private var cooldownUntilMs = 0L
    private var settleUntilMs = 0L
    private var wasListeningActive = false

    fun reset() {
        gravityInitialized = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        state = State.IDLE
        firstKnockMs = 0L
        cooldownUntilMs = 0L
        settleUntilMs = 0L
        wasListeningActive = false
    }

    fun processSample(
        x: Float,
        y: Float,
        z: Float,
        timestampMs: Long,
        sensitivity: Float,
        allowFaceDown: Boolean,
    ): KnockProcessResult {
        val threshold = thresholdForSensitivity(sensitivity)

        if (!gravityInitialized) {
            gravityX = x
            gravityY = y
            gravityZ = z
            gravityInitialized = true
        } else {
            gravityX = GRAVITY_ALPHA * gravityX + (1f - GRAVITY_ALPHA) * x
            gravityY = GRAVITY_ALPHA * gravityY + (1f - GRAVITY_ALPHA) * y
            gravityZ = GRAVITY_ALPHA * gravityZ + (1f - GRAVITY_ALPHA) * z
        }

        val gMag = sqrt(gravityX * gravityX + gravityY * gravityY + gravityZ * gravityZ)
        val isFlatGeometry = gMag > MIN_GRAVITY_MAG &&
            (abs(gravityZ) / gMag) >= FLAT_COS_THRESHOLD &&
            abs(gravityX) <= MAX_LATERAL_GRAVITY &&
            abs(gravityY) <= MAX_LATERAL_GRAVITY

        val posture = when {
            !isFlatGeometry -> SurfacePosture.TILTED_INACTIVE
            gravityZ >= 0f -> SurfacePosture.FLAT_FACE_UP
            else -> SurfacePosture.FLAT_FACE_DOWN
        }

        val isListeningActive = when (posture) {
            SurfacePosture.FLAT_FACE_UP -> true
            SurfacePosture.FLAT_FACE_DOWN -> allowFaceDown
            SurfacePosture.TILTED_INACTIVE, SurfacePosture.UNKNOWN -> false
        }

        // Apply placement settle delay when phone is newly laid flat on a desk
        if (isListeningActive && !wasListeningActive) {
            settleUntilMs = timestampMs + PLACEMENT_SETTLE_MS
            state = State.IDLE
        } else if (!isListeningActive) {
            state = State.IDLE
        }
        wasListeningActive = isListeningActive

        val linearX = x - gravityX
        val linearY = y - gravityY
        val linearZ = z - gravityZ
        val verticalImpulse = abs(linearZ)
        val lateralImpulse = hypot(linearX, linearY)
        val totalDynamic = sqrt(
            linearX * linearX + linearY * linearY + linearZ * linearZ
        )

        // Blend vertical Z impulse with attenuated total dynamic impulse so desk flex / camera
        // bumps still transfer knock energy reliably without letting pure sideways slides pass.
        val isPureHorizontalSlide = lateralImpulse > (verticalImpulse * LATERAL_RATIO_LIMIT + LATERAL_NOISE_MARGIN) &&
            verticalImpulse < threshold * 0.65f
        val effectiveImpulse = if (isPureHorizontalSlide) {
            verticalImpulse
        } else {
            max(verticalImpulse, totalDynamic * 0.85f)
        }

        val isKnockImpact = !isPureHorizontalSlide && effectiveImpulse >= threshold

        if (!isListeningActive || timestampMs < settleUntilMs) {
            return KnockProcessResult(
                posture = posture,
                isListeningActive = isListeningActive,
                verticalImpulse = effectiveImpulse,
                threshold = threshold,
                singleKnockDetected = false,
                doubleKnockDetected = false,
            )
        }

        var singleKnock = false
        var doubleKnock = false

        when (state) {
            State.COOLDOWN -> {
                if (timestampMs >= cooldownUntilMs) {
                    state = State.IDLE
                }
            }

            State.IDLE -> {
                if (isKnockImpact) {
                    firstKnockMs = timestampMs
                    state = State.FIRST_RINGDOWN
                    singleKnock = true
                }
            }

            State.FIRST_RINGDOWN -> {
                val elapsed = timestampMs - firstKnockMs
                if (elapsed > MAX_RINGDOWN_MS) {
                    // Sustained vibration or handling rather than a crisp knock
                    state = State.IDLE
                } else if (elapsed >= MIN_RINGDOWN_MS && effectiveImpulse < threshold * QUIET_RATIO) {
                    state = State.AWAITING_SECOND_KNOCK
                }
            }

            State.AWAITING_SECOND_KNOCK -> {
                val elapsed = timestampMs - firstKnockMs
                if (elapsed > MAX_DOUBLE_KNOCK_WINDOW_MS) {
                    state = State.IDLE
                    if (isKnockImpact) {
                        firstKnockMs = timestampMs
                        state = State.FIRST_RINGDOWN
                        singleKnock = true
                    }
                } else if (isKnockImpact) {
                    doubleKnock = true
                    singleKnock = true
                    state = State.COOLDOWN
                    cooldownUntilMs = timestampMs + DOUBLE_KNOCK_COOLDOWN_MS
                }
            }
        }

        return KnockProcessResult(
            posture = posture,
            isListeningActive = true,
            verticalImpulse = effectiveImpulse,
            threshold = threshold,
            singleKnockDetected = singleKnock,
            doubleKnockDetected = doubleKnock,
        )
    }

    companion object {
        private const val GRAVITY_ALPHA = 0.94f
        private const val MIN_GRAVITY_MAG = 5.0f
        private const val FLAT_COS_THRESHOLD = 0.82f // ~35 deg tilt allowance (handles camera bumps)
        private const val MAX_LATERAL_GRAVITY = 5.2f
        private const val LATERAL_RATIO_LIMIT = 2.6f
        private const val LATERAL_NOISE_MARGIN = 0.85f

        private const val PLACEMENT_SETTLE_MS = 500L
        private const val MIN_RINGDOWN_MS = 55L
        private const val MAX_RINGDOWN_MS = 280L
        private const val QUIET_RATIO = 0.72f
        private const val MAX_DOUBLE_KNOCK_WINDOW_MS = 750L
        private const val DOUBLE_KNOCK_COOLDOWN_MS = 650L

        // Real-world desk knock amplitudes range ~0.18 - 1.8 m/s^2 through a table & phone case.
        const val MIN_THRESHOLD_MPS2 = 0.14f
        const val MAX_THRESHOLD_MPS2 = 2.00f
        private const val SENSITIVITY_CURVE_EXPONENT = 1.7f

        fun thresholdForSensitivity(sensitivity: Float): Float {
            val s = sensitivity.coerceIn(0f, 1f)
            val curved = (1f - s).pow(SENSITIVITY_CURVE_EXPONENT)
            return MIN_THRESHOLD_MPS2 + (MAX_THRESHOLD_MPS2 - MIN_THRESHOLD_MPS2) * curved
        }
    }
}
