package com.ryanbarry.questlog.sensors

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShakeDetectorTest {

    private val detector = ShakeDetector(thresholdG = 2.5f, cooldownMillis = 1_000)

    @Test
    fun phoneAtRest_isNotAShake() {
        // Lying flat: only gravity on the z axis (about 1 g).
        assertFalse(detector.onReading(0f, 0f, 9.81f, timestampMillis = 0))
    }

    @Test
    fun strongMovement_isAShake() {
        assertTrue(detector.onReading(30f, 0f, 9.81f, timestampMillis = 0))
    }

    @Test
    fun secondShakeInsideCooldown_isIgnored() {
        assertTrue(detector.onReading(30f, 0f, 0f, timestampMillis = 0))
        assertFalse(detector.onReading(30f, 0f, 0f, timestampMillis = 500))
    }

    @Test
    fun shakeAfterCooldown_counts() {
        assertTrue(detector.onReading(30f, 0f, 0f, timestampMillis = 0))
        assertTrue(detector.onReading(30f, 0f, 0f, timestampMillis = 1_000))
    }
}
