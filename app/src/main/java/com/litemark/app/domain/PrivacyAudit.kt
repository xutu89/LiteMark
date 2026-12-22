package com.litemark.app.domain

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.litemark.app.model.PrivacyAuditResult
import java.io.File

object PrivacyAudit {

    private const val CAMERA_CACHE_DIR = "camera"
    private const val SHARED_CACHE_DIR = "shared"

    @Suppress("DEPRECATION")
    fun inspect(context: Context): PrivacyAuditResult {
        val packageManager = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }

        val declared = pkgInfo.requestedPermissions?.toList().orEmpty()
        val hasInternet = declared.contains(Manifest.permission.INTERNET)
        val hasNetworkState = declared.contains(Manifest.permission.ACCESS_NETWORK_STATE)
        val hasCamera = declared.contains(Manifest.permission.CAMERA)

        return PrivacyAuditResult(
            declaredPermissions = declared,
            hasInternetPermission = hasInternet,
            hasNetworkStatePermission = hasNetworkState,
            hasCameraPermission = hasCamera,
            isZeroNetworkVerified = !hasInternet && !hasNetworkState,
            tempCacheBytes = calculateTempCacheBytes(context.cacheDir)
        )
    }

    fun calculateTempCacheBytes(cacheDir: File): Long {
        val targets = listOf(File(cacheDir, CAMERA_CACHE_DIR), File(cacheDir, SHARED_CACHE_DIR))
        return targets.sumOf { dirSize(it) }
    }

    fun clearTempCache(cacheDir: File): Long {
        val before = calculateTempCacheBytes(cacheDir)
        listOf(File(cacheDir, CAMERA_CACHE_DIR), File(cacheDir, SHARED_CACHE_DIR)).forEach { dir ->
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
        return before
    }

    fun getCameraTempDir(cacheDir: File): File {
        return File(cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
    }

    fun getSharedTempDir(cacheDir: File): File {
        return File(cacheDir, SHARED_CACHE_DIR).apply { mkdirs() }
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
