package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.litemark.app.model.NormalizedPoint
import com.litemark.app.model.RedactionMode
import com.litemark.app.model.RedactionStroke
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
class RedactionRendererTest {

    /**
     * 创建一个包含高频黑白棋盘格的测试图，便于严格验证马赛克与模糊真实破坏了细节像素。
     */
    private fun createCheckerboard(w: Int = 400, h: Int = 400): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.BLACK }
        val cell = 8
        for (y in 0 until h step cell) {
            for (x in 0 until w step cell) {
                if (((x / cell) + (y / cell)) % 2 == 0) {
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cell).toFloat(), (y + cell).toFloat(), paint)
                }
            }
        }
        return bmp
    }

    private fun countDiffsInRect(a: Bitmap, b: Bitmap, x0: Int, y0: Int, x1: Int, y1: Int): Int {
        var diffs = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                if (a.getPixel(x, y) != b.getPixel(x, y)) diffs++
            }
        }
        return diffs
    }

    @Test
    fun emptyStrokes_returnsIdenticalCopy() {
        val src = createCheckerboard(120, 120)
        val out = RedactionRenderer.applyRedactions(src, emptyList())
        assertEquals(0, countDiffsInRect(src, out, 0, 0, 120, 120))
    }

    @Test
    fun allRedactionModes_modifyStrokeRegionAndPreserveFarCorner() {
        val src = createCheckerboard(400, 400)
        val strokePoints = listOf(
            NormalizedPoint(0.25f, 0.5f),
            NormalizedPoint(0.75f, 0.5f)
        )

        RedactionMode.entries.forEach { mode ->
            val out = RedactionRenderer.applyRedactions(
                src,
                listOf(RedactionStroke(points = strokePoints, mode = mode, brushSizeRatio = 0.12f))
            )
            val changedInside = countDiffsInRect(src, out, 140, 180, 260, 220)
            val changedOutside = countDiffsInRect(src, out, 0, 0, 60, 60)
            assertTrue("Mode $mode must alter stroke region, got $changedInside", changedInside > 200)
            assertEquals("Mode $mode must not alter far corner", 0, changedOutside)
        }
    }

    @Test
    fun singleTapPoint_drawsCircularMask() {
        val src = Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val out = RedactionRenderer.applyRedactions(
            src,
            listOf(
                RedactionStroke(
                    points = listOf(NormalizedPoint(0.5f, 0.5f)),
                    mode = RedactionMode.SOLID_BLACK,
                    brushSizeRatio = 0.1f
                )
            )
        )
        assertTrue(out.getPixel(150, 150) != Color.WHITE)
        assertEquals(Color.WHITE, out.getPixel(20, 20))
    }
}
