package com.ryanbarry.questlog.ui.camera

import com.ryanbarry.questlog.sensors.LightLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class FlashDecisionTest {

    @Test
    fun luxBands_matchThresholds() {
        assertEquals(LightLevel.DARK, LightLevel.fromLux(0f))
        assertEquals(LightLevel.DARK, LightLevel.fromLux(9.9f))
        assertEquals(LightLevel.DIM, LightLevel.fromLux(10f))
        assertEquals(LightLevel.BRIGHT, LightLevel.fromLux(80f))
        assertEquals(LightLevel.BRIGHT, LightLevel.fromLux(20_000f))
    }

    @Test
    fun autoFlash_firesOnlyInTheDark() {
        assertEquals(EffectiveFlash.ON, resolveFlash(FlashSetting.AUTO, LightLevel.DARK))
        assertEquals(EffectiveFlash.OFF, resolveFlash(FlashSetting.AUTO, LightLevel.DIM))
        assertEquals(EffectiveFlash.OFF, resolveFlash(FlashSetting.AUTO, LightLevel.BRIGHT))
    }

    @Test
    fun autoFlash_withoutLightSensor_fallsBackToCameraAuto() {
        assertEquals(EffectiveFlash.CAMERA_AUTO, resolveFlash(FlashSetting.AUTO, null))
    }

    @Test
    fun manualSetting_ignoresTheSensor() {
        assertEquals(EffectiveFlash.OFF, resolveFlash(FlashSetting.OFF, LightLevel.DARK))
        assertEquals(EffectiveFlash.ON, resolveFlash(FlashSetting.ON, LightLevel.BRIGHT))
    }
}
