package com.ryanbarry.questlog.sensors

/**
 * Ambient light bands from the light sensor's lux reading. Rough guide: a dark room is under 10 lux,
 * a dim living room 10 to 80, normal indoor lighting 100 or more, daylight thousands.
 */
enum class LightLevel(val description: String) {
    DARK("Low light: flash will fire"),
    DIM("Dim light: flash off, hold steady"),
    BRIGHT("Good light: flash off");

    companion object {
        const val DARK_BELOW_LUX = 10f
        const val DIM_BELOW_LUX = 80f

        fun fromLux(lux: Float): LightLevel = when {
            lux < DARK_BELOW_LUX -> DARK
            lux < DIM_BELOW_LUX -> DIM
            else -> BRIGHT
        }
    }
}
