package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.litemark.app.model.RedactionMode
import com.litemark.app.model.RedactionStroke
import com.litemark.app.model.WatermarkConfig
import kotlin.math.max
import kotlin.math.min

object RedactionRenderer {

    private val SOLID_MASK_COLOR = Color.parseColor("#111827")

    /**
     * 先应用局部脱敏摧毁底层像素，再叠加防盗水印。
     */
    fun composeFinalBitmap(
        source: Bitmap,
        strokes: List<RedactionStroke>,
        watermarkConfig: WatermarkConfig,
        currentDateText: String
    ): Bitmap {
        val redacted = applyRedactions(source, strokes)
        val canvas = Canvas(redacted)
        WatermarkRenderer.drawWatermarkOnCanvas(
            canvas = canvas,
            width = redacted.width,
            height = redacted.height,
            config = watermarkConfig,
            currentDateText = currentDateText
        )
        return redacted
    }

    /**
     * 将全部脱敏笔触合成到新副本 Bitmap 上，不修改原图。
     */
    fun applyRedactions(
        source: Bitmap,
        strokes: List<RedactionStroke>
    ): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        if (strokes.isEmpty()) return output

        val canvas = Canvas(output)
        val minSide = min(output.width, output.height).toFloat()

        // 仅在对应模式被用到时懒加载底图纹理
        val mosaicShader: BitmapShader? by lazy {
            val mosaicBitmap = createMosaicBitmap(source)
            BitmapShader(mosaicBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val blurShader: BitmapShader? by lazy {
            val blurBitmap = createBlurBitmap(source)
            BitmapShader(blurBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }

        strokes.forEach { stroke ->
            if (stroke.points.isEmpty()) return@forEach
            val strokeWidthPx = (stroke.brushSizeRatio.coerceIn(0.01f, 0.25f) * minSide).coerceAtLeast(8f)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                isDither = true
                style = Paint.Style.STROKE
                strokeWidth = strokeWidthPx
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                when (stroke.mode) {
                    RedactionMode.SOLID_BLACK -> {
                        color = SOLID_MASK_COLOR
                        shader = null
                    }

                    RedactionMode.MOSAIC -> {
                        shader = mosaicShader
                    }

                    RedactionMode.BLUR -> {
                        shader = blurShader
                    }
                }
            }

            if (stroke.points.size == 1) {
                val (cx, cy) = CoordinateMapper.normalizedToImage(
                    stroke.points[0], output.width, output.height
                )
                val dotPaint = Paint(paint).apply { style = Paint.Style.FILL }
                canvas.drawCircle(cx, cy, strokeWidthPx / 2f, dotPaint)
            } else {
                val path = Path()
                val (startX, startY) = CoordinateMapper.normalizedToImage(
                    stroke.points[0], output.width, output.height
                )
                path.moveTo(startX, startY)
                for (i in 1 until stroke.points.size) {
                    val (px, py) = CoordinateMapper.normalizedToImage(
                        stroke.points[i], output.width, output.height
                    )
                    path.lineTo(px, py)
                }
                canvas.drawPath(path, paint)
            }
        }

        return output
    }

    /**
     * 通过逐块区域均值（Box-Averaged）生成真实、均匀、不漏细笔画的马赛克纹理（API 26-35 全兼容）。
     */
    internal fun createMosaicBitmap(source: Bitmap, blockDivisor: Int = 56): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val blockSize = max(12, min(w, h) / blockDivisor)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        var by = 0
        while (by < h) {
            val yEnd = min(h, by + blockSize)
            var bx = 0
            while (bx < w) {
                val xEnd = min(w, bx + blockSize)
                var sumA = 0L
                var sumR = 0L
                var sumG = 0L
                var sumB = 0L
                var count = 0
                for (y in by until yEnd) {
                    val row = y * w
                    for (x in bx until xEnd) {
                        val px = pixels[row + x]
                        sumA += (px ushr 24) and 0xFF
                        sumR += (px ushr 16) and 0xFF
                        sumG += (px ushr 8) and 0xFF
                        sumB += px and 0xFF
                        count++
                    }
                }
                val avgColor =
                    (((sumA / count).toInt()) shl 24) or
                        (((sumR / count).toInt()) shl 16) or
                        (((sumG / count).toInt()) shl 8) or
                        ((sumB / count).toInt())
                for (y in by until yEnd) {
                    val row = y * w
                    for (x in bx until xEnd) {
                        pixels[row + x] = avgColor
                    }
                }
                bx += blockSize
            }
            by += blockSize
        }

        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    /**
     * 降采样至 1/4 + 两遍可分离滑动窗口盒式模糊 + 双线性放大（O(W*H)，API 26-35 与 Robolectric 全兼容）。
     */
    internal fun createBlurBitmap(source: Bitmap, radius: Int = 6): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val scaleDown = 4
        val sw = max(4, w / scaleDown)
        val sh = max(4, h / scaleDown)

        val small = Bitmap.createScaledBitmap(source, sw, sh, true)
        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)

        val temp = IntArray(sw * sh)
        val effectiveRadius = radius.coerceIn(2, 16)
        repeat(2) {
            boxBlurHorizontal(pixels, temp, sw, sh, effectiveRadius)
            boxBlurVertical(temp, pixels, sw, sh, effectiveRadius)
        }

        val blurredSmall = Bitmap.createBitmap(pixels, sw, sh, Bitmap.Config.ARGB_8888)
        val result = Bitmap.createScaledBitmap(blurredSmall, w, h, true)
        if (small !== source) small.recycle()
        if (blurredSmall !== result) blurredSmall.recycle()
        return result
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val window = r * 2 + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0

            for (i in -r..r) {
                val px = src[rowOffset + i.coerceIn(0, w - 1)]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }

            for (x in 0 until w) {
                dst[rowOffset + x] =
                    ((sumA / window) shl 24) or
                        ((sumR / window) shl 16) or
                        ((sumG / window) shl 8) or
                        (sumB / window)

                val outIdx = (x - r).coerceIn(0, w - 1)
                val inIdx = (x + r + 1).coerceIn(0, w - 1)
                val outPx = src[rowOffset + outIdx]
                val inPx = src[rowOffset + inIdx]

                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val window = r * 2 + 1
        for (x in 0 until w) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0

            for (i in -r..r) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                sumA += (px ushr 24) and 0xFF
                sumR += (px ushr 16) and 0xFF
                sumG += (px ushr 8) and 0xFF
                sumB += px and 0xFF
            }

            for (y in 0 until h) {
                dst[y * w + x] =
                    ((sumA / window) shl 24) or
                        ((sumR / window) shl 16) or
                        ((sumG / window) shl 8) or
                        (sumB / window)

                val outIdx = (y - r).coerceIn(0, h - 1) * w + x
                val inIdx = (y + r + 1).coerceIn(0, h - 1) * w + x
                val outPx = src[outIdx]
                val inPx = src[inIdx]

                sumA += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
                sumR += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
                sumG += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
                sumB += (inPx and 0xFF) - (outPx and 0xFF)
            }
        }
    }
}
