package com.litemark.app.domain

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.litemark.app.model.ExifFieldInfo
import com.litemark.app.model.ExifScanReport
import com.litemark.app.model.ExportFormat
import com.litemark.app.model.ExportOptions
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.max

object ExifPrivacyManager {

    const val MAX_DIMENSION = 2400

    fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDimension: Int = MAX_DIMENSION): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDimension <= 0) return 1
        var inSampleSize = 1
        val maxSide = max(rawWidth, rawHeight)
        while (maxSide / (inSampleSize * 2) >= maxDimension) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    /**
     * 扫描图片流中的敏感 EXIF 元数据及方向角。
     */
    fun scanExif(inputStream: InputStream): ExifScanReport {
        return try {
            val exif = ExifInterface(inputStream)
            val fields = mutableListOf<ExifFieldInfo>()

            val latLong = exif.latLong
            val hasGps = latLong != null && latLong.size == 2
            if (hasGps) {
                val formatted = "%.4f, %.4f".format(latLong[0], latLong[1])
                fields.add(
                    ExifFieldInfo(
                        tag = ExifInterface.TAG_GPS_LATITUDE,
                        label = "GPS 拍摄定位",
                        value = formatted,
                        isSensitive = true
                    )
                )
            } else {
                val rawLat = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE)
                if (!rawLat.isNullOrBlank()) {
                    fields.add(
                        ExifFieldInfo(
                            tag = ExifInterface.TAG_GPS_LATITUDE,
                            label = "GPS 拍摄定位",
                            value = rawLat,
                            isSensitive = true
                        )
                    )
                }
            }

            fun addTagIfPresent(tag: String, label: String) {
                val value = exif.getAttribute(tag)?.trim()
                if (!value.isNullOrEmpty()) {
                    fields.add(ExifFieldInfo(tag = tag, label = label, value = value, isSensitive = true))
                }
            }

            addTagIfPresent(ExifInterface.TAG_MAKE, "设备品牌")
            addTagIfPresent(ExifInterface.TAG_MODEL, "设备型号")
            addTagIfPresent(ExifInterface.TAG_DATETIME_ORIGINAL, "拍摄时间")
            if (fields.none { it.tag == ExifInterface.TAG_DATETIME_ORIGINAL }) {
                addTagIfPresent(ExifInterface.TAG_DATETIME, "修改时间")
            }
            addTagIfPresent(ExifInterface.TAG_SOFTWARE, "处理软件")
            addTagIfPresent(ExifInterface.TAG_ARTIST, "作者信息")
            addTagIfPresent(ExifInterface.TAG_COPYRIGHT, "版权信息")
            addTagIfPresent(ExifInterface.TAG_IMAGE_UNIQUE_ID, "图像唯一 ID")
            addTagIfPresent(ExifInterface.TAG_BODY_SERIAL_NUMBER, "机身序列号")

            val orientation = when (
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }

            ExifScanReport(
                fields = fields,
                orientationDegrees = orientation,
                hasGps = hasGps || fields.any { it.tag == ExifInterface.TAG_GPS_LATITUDE },
                isDemoSimulated = false
            )
        } catch (_: Exception) {
            ExifScanReport.Empty
        }
    }

    /**
     * 在剥离 EXIF 之前先依据方向角将像素扶正，防止竖拍证件照横倒。
     */
    fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        if (normalized == 0) return bitmap
        val matrix = Matrix().apply { postRotate(normalized.toFloat()) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        return rotated
    }

    /**
     * 重新编码输出不含任何 EXIF 敏感标签的纯净图片流。
     */
    fun encodeStrippedImage(
        bitmap: Bitmap,
        options: ExportOptions,
        outputStream: OutputStream
    ): Boolean {
        val compressFormat = when (options.format) {
            ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ExportFormat.PNG -> Bitmap.CompressFormat.PNG
        }
        val quality = if (options.format == ExportFormat.PNG) 100 else options.quality.coerceIn(60, 100)
        return bitmap.compress(compressFormat, quality, outputStream)
    }

    /**
     * 安全解码用户选中的图片 URI：限制长边防止 OOM，扫描 EXIF，并按 EXIF 方向旋转扶正。
     */
    fun decodeNormalizedBitmap(
        contentResolver: ContentResolver,
        uri: Uri,
        maxDimension: Int = MAX_DIMENSION
    ): Pair<Bitmap, ExifScanReport>? {
        val exifReport = contentResolver.openInputStream(uri)?.use { stream ->
            scanExif(stream)
        } ?: ExifScanReport.Empty

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val rawBitmap = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val scaledBitmap = scaleDownIfNeeded(rawBitmap, maxDimension)
        if (scaledBitmap !== rawBitmap) rawBitmap.recycle()

        val uprightBitmap = rotateBitmapIfNeeded(scaledBitmap, exifReport.orientationDegrees)
        if (uprightBitmap !== scaledBitmap) scaledBitmap.recycle()

        return uprightBitmap to exifReport
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
