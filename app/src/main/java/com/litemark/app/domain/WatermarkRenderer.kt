package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object WatermarkRenderer {

    private const val REFERENCE_SIDE = 1080f

    /**
     * 预览画布与导出 Bitmap 共用的唯一水印绘制入口，保证 100% 所见即所得。
     */
    fun drawWatermarkOnCanvas(
        canvas: Canvas,
        width: Int,
        height: Int,
        config: WatermarkConfig,
        currentDateText: String
    ) {
        if (width <= 0 || height <= 0) return
        val content = config.resolvedText(currentDateText)
        if (content.isBlank()) return

        val lines = content.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return

        val scale = min(width, height).toFloat() / REFERENCE_SIDE
        val alphaInt = (config.opacity.coerceIn(0.05f, 1f) * 255f).toInt()
        val fontSizePx = (config.fontSizeSp.coerceIn(14f, 96f) * scale).coerceAtLeast(10f)

        val baseRgb = config.colorArgb and 0x00FFFFFF
        val fillColor = (alphaInt shl 24) or baseRgb
        val outlineRgb = if (isLightColor(config.colorArgb)) 0x000F172A else 0x00FFFFFF
        val outlineAlpha = (alphaInt * 0.72f).toInt().coerceIn(0, 220)
        val outlineColor = (outlineAlpha shl 24) or outlineRgb

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            textSize = fontSizePx
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            style = Paint.Style.FILL
        }

        val outlinePaint = if (config.enableContrastOutline) {
            Paint(fillPaint).apply {
                color = outlineColor
                style = Paint.Style.STROKE
                strokeWidth = (fontSizePx * 0.14f).coerceAtLeast(1.5f)
                strokeJoin = Paint.Join.ROUND
            }
        } else {
            null
        }

        canvas.save()
        canvas.clipRect(0f, 0f, width.toFloat(), height.toFloat())

        when (config.layout) {
            WatermarkLayout.TILED_DIAGONAL -> drawTiledDiagonal(
                canvas, width, height, lines, config, fillPaint, outlinePaint
            )

            WatermarkLayout.CENTER_STAMP -> drawCenterStamp(
                canvas, width, height, lines, config, scale, fillPaint, outlinePaint, fillColor, outlineColor
            )

            WatermarkLayout.ANTI_CROP_GRID -> drawAntiCropGrid(
                canvas, width, height, lines, config, fillPaint, outlinePaint
            )
        }

        canvas.restore()
    }

    fun renderWatermark(
        source: Bitmap,
        config: WatermarkConfig,
        currentDateText: String
    ): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        drawWatermarkOnCanvas(canvas, output.width, output.height, config, currentDateText)
        return output
    }

    private fun drawTiledDiagonal(
        canvas: Canvas,
        width: Int,
        height: Int,
        lines: List<String>,
        config: WatermarkConfig,
        fillPaint: Paint,
        outlinePaint: Paint?
    ) {
        val lineHeight = fillPaint.textSize * 1.32f
        val maxLineWidth = lines.maxOf { fillPaint.measureText(it) }.coerceAtLeast(fillPaint.textSize * 2f)
        val blockHeight = lines.size * lineHeight
        val spacing = config.spacingFactor.coerceIn(0.8f, 2.8f)

        val stepX = max(maxLineWidth * 1.25f * (0.65f + spacing * 0.35f), fillPaint.textSize * 3.8f)
        val stepY = max(blockHeight * 1.75f * (0.6f + spacing * 0.4f), fillPaint.textSize * 3.2f)

        val diagonal = hypot(width.toFloat(), height.toFloat())
        val cx = width / 2f
        val cy = height / 2f

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(config.rotationDegrees)

        val halfSpan = diagonal * 0.78f
        var rowIndex = 0
        var y = -halfSpan
        while (y <= halfSpan) {
            val stagger = if (rowIndex % 2 == 1) stepX * 0.5f else 0f
            var x = -halfSpan - stepX + stagger
            while (x <= halfSpan + stepX) {
                drawTextBlock(canvas, lines, x, y, lineHeight, fillPaint, outlinePaint)
                x += stepX
            }
            y += stepY
            rowIndex++
        }

        canvas.restore()
    }

    private fun drawCenterStamp(
        canvas: Canvas,
        width: Int,
        height: Int,
        lines: List<String>,
        config: WatermarkConfig,
        scale: Float,
        fillPaint: Paint,
        outlinePaint: Paint?,
        fillColor: Int,
        outlineColor: Int
    ) {
        val stampFill = Paint(fillPaint).apply {
            textSize = (fillPaint.textSize * 1.55f).coerceAtMost(min(width, height) * 0.14f)
        }
        val stampOutline = outlinePaint?.let {
            Paint(it).apply {
                textSize = stampFill.textSize
                strokeWidth = (stampFill.textSize * 0.12f).coerceAtLeast(2f)
            }
        }

        val lineHeight = stampFill.textSize * 1.32f
        val maxLineWidth = lines.maxOf { stampFill.measureText(it) }.coerceAtLeast(stampFill.textSize * 3f)
        val totalHeight = lines.size * lineHeight

        val padX = stampFill.textSize * 1.08f
        val padY = stampFill.textSize * 0.7f
        val rect = RectF(
            -maxLineWidth / 2f - padX,
            -totalHeight / 2f - padY,
            maxLineWidth / 2f + padX,
            totalHeight / 2f + padY
        )

        val cornerRadius = (18f * scale).coerceAtLeast(6f)
        val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.STROKE
            strokeWidth = (7f * scale).coerceAtLeast(3f)
        }
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.STROKE
            strokeWidth = (2.6f * scale).coerceAtLeast(1.2f)
        }

        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.rotate(config.rotationDegrees)

        if (config.enableContrastOutline) {
            val haloPaint = Paint(outerBorderPaint).apply {
                color = outlineColor
                strokeWidth = outerBorderPaint.strokeWidth + 4f * scale
            }
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, haloPaint)
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, outerBorderPaint)

        val inset = (10f * scale).coerceAtLeast(4f)
        val innerRect = RectF(
            rect.left + inset,
            rect.top + inset,
            rect.right - inset,
            rect.bottom - inset
        )
        canvas.drawRoundRect(innerRect, cornerRadius * 0.7f, cornerRadius * 0.7f, innerBorderPaint)

        drawTextBlock(canvas, lines, 0f, 0f, lineHeight, stampFill, stampOutline)
        canvas.restore()
    }

    private fun drawAntiCropGrid(
        canvas: Canvas,
        width: Int,
        height: Int,
        lines: List<String>,
        config: WatermarkConfig,
        fillPaint: Paint,
        outlinePaint: Paint?
    ) {
        val gridFill = Paint(fillPaint).apply {
            textSize = (fillPaint.textSize * 1.12f).coerceAtMost(min(width, height) * 0.1f)
        }
        val gridOutline = outlinePaint?.let {
            Paint(it).apply {
                textSize = gridFill.textSize
                strokeWidth = (gridFill.textSize * 0.13f).coerceAtLeast(1.5f)
            }
        }
        val lineHeight = gridFill.textSize * 1.3f

        val anchors = listOf(
            0.22f to 0.22f,
            0.78f to 0.22f,
            0.50f to 0.50f,
            0.22f to 0.78f,
            0.78f to 0.78f
        )

        anchors.forEachIndexed { idx, (ax, ay) ->
            canvas.save()
            canvas.translate(width * ax, height * ay)
            canvas.rotate(config.rotationDegrees)
            val useFill = if (idx == 2) {
                Paint(gridFill).apply { textSize = gridFill.textSize * 1.18f }
            } else {
                gridFill
            }
            val useOutline = if (idx == 2) {
                gridOutline?.let { Paint(it).apply { textSize = useFill.textSize } }
            } else {
                gridOutline
            }
            drawTextBlock(canvas, lines, 0f, 0f, useFill.textSize * 1.3f, useFill, useOutline)
            canvas.restore()
        }
    }

    private fun drawTextBlock(
        canvas: Canvas,
        lines: List<String>,
        centerX: Float,
        centerY: Float,
        lineHeight: Float,
        fillPaint: Paint,
        outlinePaint: Paint?
    ) {
        val metrics = fillPaint.fontMetrics
        val baselineOffset = -(metrics.ascent + metrics.descent) / 2f
        val startY = centerY - ((lines.size - 1) * lineHeight) / 2f + baselineOffset
        lines.forEachIndexed { index, line ->
            val y = startY + index * lineHeight
            if (outlinePaint != null) {
                canvas.drawText(line, centerX, y, outlinePaint)
            }
            canvas.drawText(line, centerX, y, fillPaint)
        }
    }

    private fun isLightColor(argb: Int): Boolean {
        val r = Color.red(argb)
        val g = Color.green(argb)
        val b = Color.blue(argb)
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
        return luminance > 0.62
    }
}
