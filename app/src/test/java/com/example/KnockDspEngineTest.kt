package com.example

import com.example.sensor.KnockDspEngine
import com.example.sensor.KnockProcessResult
import com.example.sensor.SurfacePosture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnockDspEngineTest {

    private fun feedIdleFlat(
        engine: KnockDspEngine,
        startMs: Long,
        count: Int,
        stepMs: Long = 5L,
        zGravity: Float = 9.81f,
        sensitivity: Float = 0.60f,
        allowFaceDown: Boolean = true,
    ): Long {
        var t = startMs
        repeat(count) {
            engine.processSample(
                x = 0.03f,
                y = 0.02f,
                z = zGravity,
                timestampMs = t,
                sensitivity = sensitivity,
                allowFaceDown = allowFaceDown,
            )
            t += stepMs
        }
        return t
    }

    @Test
    fun `detects realistic gentle desk double knock at default sensitivity`() {
        val engine = KnockDspEngine()
        // 600ms settle at 200Hz (5ms step)
        var t = feedIdleFlat(engine, startMs = 0L, count = 120)

        // Realistic gentle desk knock (~0.65 m/s^2 delta, 10ms peak)
        val k1 = engine.processSample(0.05f, 0.04f, 10.48f, t, 0.60f, true)
        assertEquals(SurfacePosture.FLAT_FACE_UP, k1.posture)
        assertTrue(k1.singleKnockDetected)
        assertFalse(k1.doubleKnockDetected)
        t += 5L

        // Ringdown + natural 180ms gap between knocks
        t = feedIdleFlat(engine, startMs = t, count = 36)

        // Second desk knock (~0.62 m/s^2 delta)
        val k2 = engine.processSample(0.05f, 0.04f, 10.45f, t, 0.60f, true)
        assertTrue(k2.doubleKnockDetected)
    }

    @Test
    fun `detects light tap at high sensitivity`() {
        val engine = KnockDspEngine()
        var t = feedIdleFlat(engine, startMs = 0L, count = 120, sensitivity = 0.90f)

        // Very soft finger tap (~0.24 m/s^2 delta)
        val k1 = engine.processSample(0.03f, 0.02f, 10.06f, t, 0.90f, true)
        assertTrue(k1.singleKnockDetected)
        t += 5L
        t = feedIdleFlat(engine, startMs = t, count = 30, sensitivity = 0.90f)
        val k2 = engine.processSample(0.03f, 0.02f, 10.06f, t, 0.90f, true)
        assertTrue(k2.doubleKnockDetected)
    }

    @Test
    fun `detects double knock face down only when allowFaceDown is enabled`() {
        val engineAllowed = KnockDspEngine()
        var t = feedIdleFlat(engineAllowed, 0L, 120, zGravity = -9.81f, allowFaceDown = true)
        engineAllowed.processSample(0f, 0f, -10.7f, t, 0.60f, true)
        t += 5L
        t = feedIdleFlat(engineAllowed, t, 36, zGravity = -9.81f, allowFaceDown = true)
        val resultAllowed = engineAllowed.processSample(0f, 0f, -10.7f, t, 0.60f, true)
        assertEquals(SurfacePosture.FLAT_FACE_DOWN, resultAllowed.posture)
        assertTrue(resultAllowed.doubleKnockDetected)

        val engineBlocked = KnockDspEngine()
        var t2 = feedIdleFlat(engineBlocked, 0L, 120, zGravity = -9.81f, allowFaceDown = false)
        engineBlocked.processSample(0f, 0f, -10.7f, t2, 0.60f, false)
        t2 += 5L
        t2 = feedIdleFlat(engineBlocked, t2, 36, zGravity = -9.81f, allowFaceDown = false)
        val resultBlocked = engineBlocked.processSample(0f, 0f, -10.7f, t2, 0.60f, false)
        assertFalse(resultBlocked.isListeningActive)
        assertFalse(resultBlocked.doubleKnockDetected)
    }

    @Test
    fun `ignores knocks when phone is tilted or held upright`() {
        val engine = KnockDspEngine()
        var t = 0L
        repeat(120) {
            engine.processSample(0.1f, 8.5f, 4.8f, t, 0.8f, true)
            t += 5L
        }
        val k1 = engine.processSample(0.1f, 8.5f, 6.2f, t, 0.8f, true)
        assertEquals(SurfacePosture.TILTED_INACTIVE, k1.posture)
        assertFalse(k1.isListeningActive)
        assertFalse(k1.singleKnockDetected)
        t += 180L
        val k2 = engine.processSample(0.1f, 8.5f, 6.2f, t, 0.8f, true)
        assertFalse(k2.doubleKnockDetected)
    }

    @Test
    fun `rejects pure horizontal sliding even when resting flat`() {
        val engine = KnockDspEngine()
        var t = feedIdleFlat(engine, 0L, 120)

        // Pure lateral X slide with negligible Z impulse
        val slide1 = engine.processSample(4.5f, 0.1f, 9.85f, t, 0.60f, true)
        assertFalse(slide1.singleKnockDetected)
        t += 160L
        val slide2 = engine.processSample(4.5f, 0.1f, 9.85f, t, 0.60f, true)
        assertFalse(slide2.doubleKnockDetected)
    }

    @Test
    fun `sensitivity slider lowers threshold monotonically`() {
        val firmThreshold = KnockDspEngine.thresholdForSensitivity(0.0f)
        val mediumThreshold = KnockDspEngine.thresholdForSensitivity(0.5f)
        val lightThreshold = KnockDspEngine.thresholdForSensitivity(1.0f)

        assertTrue(firmThreshold > mediumThreshold)
        assertTrue(mediumThreshold > lightThreshold)

        // A gentle 0.45 m/s^2 knock triggers at high sensitivity (0.85) but not firm (0.1)
        val firmEngine = KnockDspEngine()
        val t1 = feedIdleFlat(firmEngine, 0L, 120, sensitivity = 0.1f)
        val rFirm1: KnockProcessResult = firmEngine.processSample(0f, 0f, 10.26f, t1, 0.1f, true)
        assertFalse(rFirm1.singleKnockDetected)

        val lightEngine = KnockDspEngine()
        var t2 = feedIdleFlat(lightEngine, 0L, 120, sensitivity = 0.85f)
        val rLight1 = lightEngine.processSample(0f, 0f, 10.26f, t2, 0.85f, true)
        assertTrue(rLight1.singleKnockDetected)
        t2 += 5L
        t2 = feedIdleFlat(lightEngine, t2, 36, sensitivity = 0.85f)
        val rLight2 = lightEngine.processSample(0f, 0f, 10.26f, t2, 0.85f, true)
        assertTrue(rLight2.doubleKnockDetected)
    }

    @Test
    fun `cooldown prevents triple knock from re-triggering immediately`() {
        val engine = KnockDspEngine()
        var t = feedIdleFlat(engine, 0L, 120)

        engine.processSample(0f, 0f, 11.2f, t, 0.60f, true)
        t += 5L
        t = feedIdleFlat(engine, t, 36)
        val second = engine.processSample(0f, 0f, 11.2f, t, 0.60f, true)
        assertTrue(second.doubleKnockDetected)
        t += 5L
        t = feedIdleFlat(engine, t, 36)
        val third = engine.processSample(0f, 0f, 11.2f, t, 0.60f, true)
        assertFalse(third.doubleKnockDetected)
    }
}
