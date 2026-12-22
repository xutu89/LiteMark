package com.litemark.app.domain

import com.litemark.app.model.NormalizedPoint

data class ImageViewportRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    fun contains(x: Float, y: Float): Boolean {
        return x in left..right && y in top..bottom
    }
}

object CoordinateMapper {

    /**
     * 计算图片在 ContentScale.Fit 模式下于 Viewport 内的精确绘制矩形。
     */
    fun computeFitRect(
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): ImageViewportRect {
        if (viewportWidth <= 0f || viewportHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) {
            return ImageViewportRect(0f, 0f, 0f, 0f)
        }
        val imageAspect = imageWidth.toFloat() / imageHeight.toFloat()
        val viewAspect = viewportWidth / viewportHeight

        return if (imageAspect > viewAspect) {
            val drawWidth = viewportWidth
            val drawHeight = viewportWidth / imageAspect
            val top = (viewportHeight - drawHeight) / 2f
            ImageViewportRect(0f, top, drawWidth, drawHeight)
        } else {
            val drawHeight = viewportHeight
            val drawWidth = viewportHeight * imageAspect
            val left = (viewportWidth - drawWidth) / 2f
            ImageViewportRect(left, 0f, drawWidth, drawHeight)
        }
    }

    /**
     * 将视图坐标转换为图片归一化坐标 [0, 1]。落在留白/黑边外时返回 null。
     */
    fun viewToNormalized(
        viewX: Float,
        viewY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): NormalizedPoint? {
        val rect = computeFitRect(viewportWidth, viewportHeight, imageWidth, imageHeight)
        if (rect.width <= 0f || rect.height <= 0f || !rect.contains(viewX, viewY)) {
            return null
        }
        return NormalizedPoint(
            x = ((viewX - rect.left) / rect.width).coerceIn(0f, 1f),
            y = ((viewY - rect.top) / rect.height).coerceIn(0f, 1f)
        )
    }

    /**
     * 将视图坐标转换为图片归一化坐标并钳制到图片边界（用于拖动涂抹时延续笔触）。
     */
    fun viewToNormalizedClamped(
        viewX: Float,
        viewY: Float,
        viewportWidth: Float,
        viewportHeight: Float,
        imageWidth: Int,
        imageHeight: Int
    ): NormalizedPoint {
        val rect = computeFitRect(viewportWidth, viewportHeight, imageWidth, imageHeight)
        if (rect.width <= 0f || rect.height <= 0f) {
            return NormalizedPoint(0f, 0f)
        }
        return NormalizedPoint(
            x = ((viewX - rect.left) / rect.width).coerceIn(0f, 1f),
            y = ((viewY - rect.top) / rect.height).coerceIn(0f, 1f)
        )
    }

    fun normalizedToImage(
        point: NormalizedPoint,
        imageWidth: Int,
        imageHeight: Int
    ): Pair<Float, Float> {
        val x = point.x.coerceIn(0f, 1f) * imageWidth.coerceAtLeast(1)
        val y = point.y.coerceIn(0f, 1f) * imageHeight.coerceAtLeast(1)
        return x to y
    }

    fun normalizedToView(
        point: NormalizedPoint,
        rect: ImageViewportRect
    ): Pair<Float, Float> {
        val x = rect.left + point.x.coerceIn(0f, 1f) * rect.width
        val y = rect.top + point.y.coerceIn(0f, 1f) * rect.height
        return x to y
    }
}
