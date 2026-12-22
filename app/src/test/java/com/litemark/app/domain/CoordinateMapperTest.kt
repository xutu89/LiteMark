package com.litemark.app.domain

import com.litemark.app.model.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateMapperTest {

    @Test
    fun landscapeImageInSquareViewport_computesLetterboxRect() {
        val rect = CoordinateMapper.computeFitRect(
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 2000,
            imageHeight = 1000
        )
        assertEquals(0f, rect.left, 0.01f)
        assertEquals(250f, rect.top, 0.01f)
        assertEquals(1000f, rect.width, 0.01f)
        assertEquals(500f, rect.height, 0.01f)
    }

    @Test
    fun portraitImageInSquareViewport_computesPillarboxRect() {
        val rect = CoordinateMapper.computeFitRect(
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 1000,
            imageHeight = 2000
        )
        assertEquals(250f, rect.left, 0.01f)
        assertEquals(0f, rect.top, 0.01f)
        assertEquals(500f, rect.width, 0.01f)
        assertEquals(1000f, rect.height, 0.01f)
    }

    @Test
    fun tapOutsideImageBounds_returnsNull() {
        val outsideTop = CoordinateMapper.viewToNormalized(
            viewX = 500f,
            viewY = 100f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 2000,
            imageHeight = 1000
        )
        assertNull(outsideTop)

        val outsideBottom = CoordinateMapper.viewToNormalized(
            viewX = 500f,
            viewY = 900f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 2000,
            imageHeight = 1000
        )
        assertNull(outsideBottom)
    }

    @Test
    fun tapInsideImageCenter_mapsToHalfHalf() {
        val point = CoordinateMapper.viewToNormalized(
            viewX = 500f,
            viewY = 500f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 2000,
            imageHeight = 1000
        )
        assertNotNull(point)
        assertEquals(0.5f, point!!.x, 0.001f)
        assertEquals(0.5f, point.y, 0.001f)
    }

    @Test
    fun viewToNormalizedClamped_clampsDragBeyondEdges() {
        val clamped = CoordinateMapper.viewToNormalizedClamped(
            viewX = -150f,
            viewY = 1200f,
            viewportWidth = 1000f,
            viewportHeight = 1000f,
            imageWidth = 2000,
            imageHeight = 1000
        )
        assertEquals(0f, clamped.x, 0.001f)
        assertEquals(1f, clamped.y, 0.001f)
    }

    @Test
    fun normalizedToImage_mapsCorrectlyForExtremeAspectRatio() {
        val (x, y) = CoordinateMapper.normalizedToImage(
            point = NormalizedPoint(0.25f, 0.75f),
            imageWidth = 4000,
            imageHeight = 800
        )
        assertEquals(1000f, x, 0.01f)
        assertEquals(600f, y, 0.01f)
    }

    @Test
    fun zeroViewportOrImage_returnsEmptyRectAndNull() {
        val rect = CoordinateMapper.computeFitRect(0f, 1000f, 100, 100)
        assertTrue(rect.width == 0f && rect.height == 0f)
        assertNull(CoordinateMapper.viewToNormalized(10f, 10f, 0f, 1000f, 100, 100))
    }
}
