package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkPresetColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WatermarkRendererTest {

    private fun createWhiteCanvas(w: Int = 800, h: Int = 600): Bitmap {
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
    }

    private fun countChangedPixels(base: Bitmap, modified: Bitmap): Int {
        var changed = 0
        for (y in 0 until base.height step 2) {
            for (x in 0 until base.width step 2) {
                if (base.getPixel(x, y) != modified.getPixel(x, y)) {
                    changed++
                }
            }
        }
        return changed
    }

    @Test
    fun allThreeLayouts_renderVisiblePixels() {
        val base = createWhiteCanvas()
        WatermarkLayout.entries.forEach { layout ->
            val config = WatermarkConfig(
                text = "ONLY FOR RENT\nNO OTHER USE",
                layout = layout,
                colorArgb = WatermarkPresetColors.AlertRed.argb,
                opacity = 0.65f,
                includeDate = true
            )
            val result = WatermarkRenderer.renderWatermark(base, config, "2026-12-24")
            val changed = countChangedPixels(base, result)
            assertTrue("Layout $layout should draw visible pixels, got $changed", changed > 200)
        }
    }

    @Test
    fun blankText_doesNotCrashOrAlterBitmap() {
        val base = createWhiteCanvas(400, 300)
        val config = WatermarkConfig(text = "   ", includeDate = true)
        val result = WatermarkRenderer.renderWatermark(base, config, "2026-12-24")
        assertEquals(0, countChangedPixels(base, result))
    }

    @Test
    fun opacityDifference_producesDistinctPixelValues() {
        val base = createWhiteCanvas(600, 400)
        val lowOpacity = WatermarkRenderer.renderWatermark(
            base,
            WatermarkConfig(
                text = "TEST",
                layout = WatermarkLayout.CENTER_STAMP,
                opacity = 0.25f,
                rotationDegrees = 0f,
                includeDate = false,
                colorArgb = Color.BLACK,
                enableContrastOutline = false
            ),
            ""
        )
        val highOpacity = WatermarkRenderer.renderWatermark(
            base,
            WatermarkConfig(
                text = "TEST",
                layout = WatermarkLayout.CENTER_STAMP,
                opacity = 0.90f,
                rotationDegrees = 0f,
                includeDate = false,
                colorArgb = Color.BLACK,
                enableContrastOutline = false
            ),
            ""
        )
        assertTrue(countChangedPixels(lowOpacity, highOpacity) > 100)
    }

    @Test
    fun resolvedText_respectsIncludeDateFlag() {
        val withDate = WatermarkConfig(text = "DEMO", includeDate = true).resolvedText("2026-12-24")
        val withoutDate = WatermarkConfig(text = "DEMO", includeDate = false).resolvedText("2026-12-24")
        assertEquals("DEMO\n2026-12-24", withDate)
        assertEquals("DEMO", withoutDate)
    }
}
