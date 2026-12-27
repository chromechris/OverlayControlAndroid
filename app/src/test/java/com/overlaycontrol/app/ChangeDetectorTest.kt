package com.overlaycontrol.app

import com.overlaycontrol.app.engine.ChangeDetector
import com.overlaycontrol.app.engine.SampledCircle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChangeDetectorTest {

    private fun rgbOf(vararg values: Int): ByteArray =
        ByteArray(values.size) { values[it].toByte() }

    @Test
    fun compareRgbArrays_respectsToleranceAndIdenticalFrames() {
        val ref = rgbOf(
            10, 20, 30,
            100, 100, 100,
            50, 60, 70
        )
        val res0 = ChangeDetector.compareRgbArrays(ref, ref.copyOf(), pixelTolerance = 20)
        assertEquals(0.0, res0.changedPercent, 0.001)

        // Shift every channel by 15 (< tolerance 20) -> 0%
        val subtle = rgbOf(
            25, 35, 45,
            115, 115, 115,
            65, 75, 85
        )
        val resSubtle = ChangeDetector.compareRgbArrays(ref, subtle, pixelTolerance = 20)
        assertEquals(0.0, resSubtle.changedPercent, 0.001)

        // Shift one channel by 40 (>= tolerance 20) on all 3 pixels -> 100%
        val big = rgbOf(
            50, 20, 30,
            100, 140, 100,
            50, 60, 110
        )
        val resBig = ChangeDetector.compareRgbArrays(ref, big, pixelTolerance = 20)
        assertEquals(100.0, resBig.changedPercent, 0.001)
    }

    @Test
    fun compareRgbArrays_shapeMaskIgnoresBackgroundChanges() {
        // Pixels 0 & 1 are background (change wildly); pixel 2 is shape (unchanged)
        val ref = rgbOf(
            10, 10, 10,
            20, 20, 20,
            240, 240, 240
        )
        val cur = rgbOf(
            255, 0, 0,
            0, 255, 0,
            240, 240, 240
        )
        val mask = booleanArrayOf(false, false, true)
        val res = ChangeDetector.compareRgbArrays(ref, cur, pixelTolerance = 30, shapeMask = mask)
        assertEquals(1, res.sampledPixels)
        assertEquals(0, res.changedPixels)
        assertEquals(0.0, res.changedPercent, 0.001)
    }

    @Test
    fun measureColorMatch_matchesDeepBlueAndRejectsDarkTealAndWhite() {
        val rgb = rgbOf(
            0, 16, 230,    // deep blue -> MATCH
            22, 39, 65,    // dark teal map background -> REJECT
            250, 250, 250, // bright white -> REJECT
            10, 12, 210    // glowing blue -> MATCH
        )
        val res = ChangeDetector.measureColorMatch(
            currentRgb = rgb,
            targetR = 0, targetG = 16, targetB = 230,
            shadeTolerance = 42
        )
        assertEquals(4, res.sampledPixels)
        assertEquals(2, res.changedPixels)
        assertEquals(50.0, res.changedPercent, 0.001)
    }

    @Test
    fun detectShapeMask_isolatesForegroundPathFromBackground() {
        // 80 dark teal background pixels + 20 bright white foreground pixels
        val n = 100
        val rgb = ByteArray(n * 3)
        val coords = FloatArray(n * 2)
        for (k in 0 until n) {
            val isFg = k >= 80
            val i = k * 3
            if (isFg) {
                rgb[i] = 250.toByte()
                rgb[i + 1] = 250.toByte()
                rgb[i + 2] = 250.toByte()
            } else {
                rgb[i] = 20
                rgb[i + 1] = 60
                rgb[i + 2] = 80
            }
            coords[k * 2] = (k % 10) / 10f - 0.5f
            coords[k * 2 + 1] = (k / 10) / 10f - 0.5f
        }
        val mr = ChangeDetector.detectShapeMask(SampledCircle(rgb, coords, n), sensitivity = 45)
        assertEquals(20, mr.maskPixelCount)
        assertEquals(20.0, mr.coveragePercent, 0.001)
        assertTrue(mr.dominantShapeRgb[0] >= 240)
    }

    @Test
    fun rgbToHsv_convertsPrimaryColorsAndWhite() {
        val hsv = FloatArray(3)
        ChangeDetector.rgbToHsv(255, 0, 0, hsv)
        assertEquals(0f, hsv[0], 0.5f)
        assertEquals(1f, hsv[1], 0.01f)
        assertEquals(1f, hsv[2], 0.01f)

        ChangeDetector.rgbToHsv(0, 0, 255, hsv)
        assertEquals(240f, hsv[0], 0.5f)
        assertEquals(1f, hsv[1], 0.01f)

        ChangeDetector.rgbToHsv(250, 250, 250, hsv)
        assertEquals(0f, hsv[1], 0.01f)
        assertTrue(hsv[2] > 0.95f)
    }
}
