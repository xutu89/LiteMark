package com.litemark.app.domain

import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import com.litemark.app.model.ExportFormat
import com.litemark.app.model.ExportOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExifPrivacyManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun calculateInSampleSize_downsamplesLargePhotos() {
        assertEquals(1, ExifPrivacyManager.calculateInSampleSize(1200, 900, 2400))
        assertEquals(2, ExifPrivacyManager.calculateInSampleSize(6000, 4000, 2400))
        assertEquals(4, ExifPrivacyManager.calculateInSampleSize(12000, 9000, 2400))
    }

    @Test
    fun scanExif_rotate_andStrip_removesAllSensitiveMetadata() {
        val originalFile = tempFolder.newFile("with_exif.jpg")
        val bmp = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.LTGRAY)
        }
        FileOutputStream(originalFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        // 写入 GPS、机型、品牌、拍摄时间、软件及 90 度旋转角
        val exif = ExifInterface(originalFile.absolutePath)
        exif.setLatLong(31.2304, 121.4737)
        exif.setAttribute(ExifInterface.TAG_MAKE, "TestBrand")
        exif.setAttribute(ExifInterface.TAG_MODEL, "TestPhone X")
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, "2026:12:24 10:11:12")
        exif.setAttribute(ExifInterface.TAG_SOFTWARE, "CameraApp 1.0")
        exif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
        exif.saveAttributes()

        // 1. 扫描验证能检出全部隐私字段与旋转角
        val beforeReport = FileInputStream(originalFile).use { ExifPrivacyManager.scanExif(it) }
        assertTrue("Should detect GPS", beforeReport.hasGps)
        assertEquals(90, beforeReport.orientationDegrees)
        assertTrue("Should detect >= 5 sensitive tags, got ${beforeReport.sensitiveCount}", beforeReport.sensitiveCount >= 5)

        // 2. 先扶正像素宽高互换
        val rotated = ExifPrivacyManager.rotateBitmapIfNeeded(bmp, beforeReport.orientationDegrees)
        assertEquals(200, rotated.width)
        assertEquals(400, rotated.height)

        // 3. 重新编码剥离 EXIF
        val strippedFile = File(tempFolder.root, "stripped.jpg")
        FileOutputStream(strippedFile).use { out ->
            assertTrue(
                ExifPrivacyManager.encodeStrippedImage(
                    rotated,
                    ExportOptions(format = ExportFormat.JPEG, quality = 90, stripExif = true),
                    out
                )
            )
        }

        // 4. 二次扫描必须完全干净
        val afterReport = FileInputStream(strippedFile).use { ExifPrivacyManager.scanExif(it) }
        assertFalse("GPS must be stripped", afterReport.hasGps)
        assertEquals("Sensitive EXIF count must be 0 after strip", 0, afterReport.sensitiveCount)
        assertEquals("Orientation must be reset to 0", 0, afterReport.orientationDegrees)
    }
}
