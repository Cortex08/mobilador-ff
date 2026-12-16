package com.mobilador.ff.domain.engine

import com.mobilador.ff.Assert
import com.mobilador.ff.Test
import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.domain.model.SensitivitySettings

class SensitivityManagerTest {

    @Test
    fun defaultSettingsAreMedium() {
        val s = SensitivitySettings()
        Assert.assertEquals(SensitivityPreset.MEDIUM, s.preset)
        Assert.assertEquals(1.0f, s.horizontal)
        Assert.assertEquals(1.0f, s.vertical)
        Assert.assertEquals(1.0f, s.cursorSpeed)
    }

    @Test
    fun applyPresetLow() {
        val s = SensitivityManager.applyPreset(SensitivitySettings(), SensitivityPreset.LOW)
        Assert.assertEquals(SensitivityPreset.LOW, s.preset)
        Assert.assertEquals(0.6f, s.horizontal)
        Assert.assertEquals(0.6f, s.vertical)
        Assert.assertEquals(0.8f, s.cursorSpeed)
    }

    @Test
    fun applyPresetHigh() {
        val s = SensitivityManager.applyPreset(SensitivitySettings(), SensitivityPreset.HIGH)
        Assert.assertEquals(SensitivityPreset.HIGH, s.preset)
        Assert.assertEquals(1.6f, s.horizontal)
        Assert.assertEquals(1.6f, s.vertical)
        Assert.assertEquals(1.4f, s.cursorSpeed)
    }

    @Test
    fun applyPresetCustomPreservesValues() {
        val original = SensitivitySettings(horizontal = 2.0f, vertical = 0.5f, preset = SensitivityPreset.CUSTOM)
        val result = SensitivityManager.applyPreset(original, SensitivityPreset.CUSTOM)
        Assert.assertEquals(2.0f, result.horizontal)
        Assert.assertEquals(0.5f, result.vertical)
    }

    @Test
    fun sanitizeClampsMinimum() {
        val s = SensitivitySettings(horizontal = -1.0f, vertical = 0.01f, acceleration = 0.0f, cursorSpeed = -5.0f)
        val r = SensitivityManager.sanitize(s)
        Assert.assertTrue("horizontal >= MIN", r.horizontal >= SensitivityManager.MIN_VALUE)
        Assert.assertTrue("vertical >= MIN", r.vertical >= SensitivityManager.MIN_VALUE)
        Assert.assertTrue("acceleration >= 1", r.acceleration >= SensitivityManager.MIN_ACCELERATION)
        Assert.assertTrue("cursorSpeed >= MIN", r.cursorSpeed >= SensitivityManager.MIN_VALUE)
    }

    @Test
    fun sanitizeClampsMaximum() {
        val s = SensitivitySettings(horizontal = 100.0f, vertical = 100.0f, acceleration = 100.0f, cursorSpeed = 100.0f)
        val r = SensitivityManager.sanitize(s)
        Assert.assertTrue("horizontal <= MAX", r.horizontal <= SensitivityManager.MAX_VALUE)
        Assert.assertTrue("vertical <= MAX", r.vertical <= SensitivityManager.MAX_VALUE)
        Assert.assertTrue("acceleration <= MAX_ACCEL", r.acceleration <= SensitivityManager.MAX_ACCELERATION)
        Assert.assertTrue("cursorSpeed <= MAX", r.cursorSpeed <= SensitivityManager.MAX_VALUE)
    }

    @Test
    fun editMarksCustom() {
        val s = SensitivitySettings(preset = SensitivityPreset.MEDIUM)
        val r = SensitivityManager.edit(s) { it.copy(horizontal = 1.5f) }
        Assert.assertEquals(SensitivityPreset.CUSTOM, r.preset)
        Assert.assertEquals(1.5f, r.horizontal)
    }

    @Test
    fun scaleAimWithNoAcceleration() {
        // accelerationEnabled = false por padrão → fator = 1.0
        val s = SensitivitySettings(horizontal = 2.0f, vertical = 1.5f, movementMultiplier = 1.0f)
        val dx = 10.0f
        val dy = 5.0f
        val (sx, sy) = SensitivityManager.scaleAim(dx, dy, s)
        Assert.assertEquals(20.0f, sx)   // 10 * 2.0 * 1.0 * 1.0
        Assert.assertEquals(7.5f, sy)    // 5 * 1.5 * 1.0 * 1.0
    }

    @Test
    fun scaleAimWithAcceleration() {
        val s = SensitivitySettings(
            horizontal = 1.0f, vertical = 1.0f,
            movementMultiplier = 1.0f,
            accelerationEnabled = true, acceleration = 2.0f
        )
        val dx = 3.0f
        val dy = 4.0f
        // magnitude = 5.0, fator = min(5.0^(2-1), 4.0) = min(5.0, 4.0) = 4.0
        val (sx, sy) = SensitivityManager.scaleAim(dx, dy, s)
        Assert.assertEquals(12.0f, sx)  // 3 * 1.0 * 1.0 * 4.0
        Assert.assertEquals(16.0f, sy)  // 4 * 1.0 * 1.0 * 4.0
    }

    @Test
    fun scaleCursor() {
        val s = SensitivitySettings(cursorSpeed = 2.0f)
        val (sx, sy) = SensitivityManager.scaleCursor(5.0f, 3.0f, s)
        Assert.assertEquals(10.0f, sx)
        Assert.assertEquals(6.0f, sy)
    }

    @Test
    fun scaleCursorZeroDelta() {
        val s = SensitivitySettings(cursorSpeed = 2.0f)
        val (sx, sy) = SensitivityManager.scaleCursor(0.0f, 0.0f, s)
        Assert.assertEquals(0.0f, sx)
        Assert.assertEquals(0.0f, sy)
    }
}
