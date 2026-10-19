package com.ryanbarry.questlog.sensors

import kotlin.math.sqrt

/**
 * Turns raw accelerometer readings into "the phone was shaken" events.
 * Pure Kotlin with no Android types, so the maths can be unit tested on the JVM.
 *
 * At rest the accelerometer reads about 1 g (gravity). A deliberate shake pushes the total force
 * well past that, so a reading above [thresholdG] counts as a shake. [cooldownMillis] stops one
 * shake (which produces many readings) from firing several events.
 */
class ShakeDetector(
    private val thresholdG: Float = 2.5f,
    private val cooldownMillis: Long = 1_000,
) {
    private var lastShakeAt: Long? = null

    /** Returns true when this reading completes a shake. Axis values are in m/s². */
    fun onReading(x: Float, y: Float, z: Float, timestampMillis: Long): Boolean {
        val gForce = sqrt(x * x + y * y + z * z) / STANDARD_GRAVITY
        if (gForce < thresholdG) return false
        val last = lastShakeAt
        if (last != null && timestampMillis - last < cooldownMillis) return false
        lastShakeAt = timestampMillis
        return true
    }

    private companion object {
        const val STANDARD_GRAVITY = 9.80665f
    }
}
