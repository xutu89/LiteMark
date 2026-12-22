package com.litemark.app.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.litemark.app.domain.ExifPrivacyManager
import com.litemark.app.domain.PrivacyAudit
import com.litemark.app.model.ExportOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportResult(
    val galleryUri: Uri,
    val shareUri: Uri,
    val displayPath: String,
    val fileSizeBytes: Long,
    val fileName: String
)

object ImageExporter {

    private const val ALBUM_FOLDER = "LiteMark"

    fun exportToGalleryAndShare(
        context: Context,
        bitmap: Bitmap,
        options: ExportOptions
    ): ExportResult {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "LiteMark_${timestamp}.${options.format.extension}"

        // 先编码为无 EXIF 的纯净字节流
        val buffer = ByteArrayOutputStream()
        val encoded = ExifPrivacyManager.encodeStrippedImage(bitmap, options, buffer)
        check(encoded) { "图片编码失败" }
        val bytes = buffer.toByteArray()

        // 1. 写入临时 shared/ 目录供系统分享使用
        val sharedDir = PrivacyAudit.getSharedTempDir(context.cacheDir)
        val sharedFile = File(sharedDir, fileName)
        FileOutputStream(sharedFile).use { out ->
            out.write(bytes)
            out.flush()
        }
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            sharedFile
        )

        // 2. 通过 Scoped Storage (API 29+) 或兼容路径写入系统相册 Pictures/LiteMark
        val (galleryUri, displayPath) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStoreQ(context, fileName, options.format.mimeType, bytes)
        } else {
            saveLegacyGallery(context, fileName, bytes)
        }

        return ExportResult(
            galleryUri = galleryUri,
            shareUri = shareUri,
            displayPath = displayPath,
            fileSizeBytes = bytes.size.toLong(),
            fileName = fileName
        )
    }

    private fun saveWithMediaStoreQ(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): Pair<Uri, String> {
        val relativePath = "${Environment.DIRECTORY_PICTURES}/$ALBUM_FOLDER"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("无法在相册创建文件")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("无法写入相册输出流")

            val doneValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            return uri to "$relativePath/$fileName"
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacyGallery(
        context: Context,
        fileName: String,
        bytes: ByteArray
    ): Pair<Uri, String> {
        val picturesDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            ALBUM_FOLDER
        ).apply { mkdirs() }
        val file = File(picturesDir, fileName)
        FileOutputStream(file).use { out ->
            out.write(bytes)
            out.flush()
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DATA, file.absolutePath)
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        }
        val insertedUri = context.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values
        ) ?: Uri.fromFile(file)
        return insertedUri to "Pictures/$ALBUM_FOLDER/$fileName"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        return "%.2f MB".format(mb)
    }
}
