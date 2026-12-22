package com.litemark.app.model

import java.util.UUID

enum class WatermarkLayout(val displayName: String, val shortName: String) {
    TILED_DIAGONAL("全图斜向平铺", "平铺"),
    CENTER_STAMP("居中防盗印章", "印章"),
    ANTI_CROP_GRID("五点防裁切矩阵", "五点")
}

data class WatermarkColorOption(
    val name: String,
    val argb: Int
)

object WatermarkPresetColors {
    val DeepSlate = WatermarkColorOption("深灰墨", 0xFF1E293B.toInt())
    val PureWhite = WatermarkColorOption("纯白", 0xFFFFFFFF.toInt())
    val AlertRed = WatermarkColorOption("警示红", 0xFFDC2626.toInt())
    val Celadon = WatermarkColorOption("青瓷绿", 0xFF0F766E.toInt())
    val Amber = WatermarkColorOption("琥珀橙", 0xFFD97706.toInt())
    val InkBlack = WatermarkColorOption("深墨黑", 0xFF0F172A.toInt())
    val CoolGray = WatermarkColorOption("淡蓝灰", 0xFF64748B.toInt())

    val all: List<WatermarkColorOption> = listOf(
        DeepSlate, PureWhite, AlertRed, Celadon, Amber, InkBlack, CoolGray
    )
}

data class WatermarkConfig(
    val text: String = "仅供租房签约使用\n再次复印或他用无效",
    val layout: WatermarkLayout = WatermarkLayout.TILED_DIAGONAL,
    val fontSizeSp: Float = 38f,
    val opacity: Float = 0.42f,
    val rotationDegrees: Float = -28f,
    val spacingFactor: Float = 1.4f,
    val colorArgb: Int = WatermarkPresetColors.AlertRed.argb,
    val includeDate: Boolean = true,
    val enableContrastOutline: Boolean = true
) {
    fun resolvedText(dateText: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        return if (includeDate && dateText.isNotBlank()) {
            "$trimmed\n$dateText"
        } else {
            trimmed
        }
    }
}

data class WatermarkTemplate(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val text: String,
    val layout: WatermarkLayout = WatermarkLayout.TILED_DIAGONAL,
    val colorArgb: Int = WatermarkPresetColors.AlertRed.argb,
    val isCustom: Boolean = false
)

enum class RedactionMode(val displayName: String) {
    MOSAIC("马赛克"),
    BLUR("柔焦模糊"),
    SOLID_BLACK("纯黑遮挡")
}

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

data class RedactionStroke(
    val points: List<NormalizedPoint>,
    val mode: RedactionMode = RedactionMode.MOSAIC,
    val brushSizeRatio: Float = 0.045f
)

data class ExifFieldInfo(
    val tag: String,
    val label: String,
    val value: String,
    val isSensitive: Boolean = true
)

data class ExifScanReport(
    val fields: List<ExifFieldInfo> = emptyList(),
    val orientationDegrees: Int = 0,
    val hasGps: Boolean = false,
    val isDemoSimulated: Boolean = false
) {
    val sensitiveCount: Int
        get() = fields.count { it.isSensitive }

    companion object {
        val Empty = ExifScanReport()
    }
}

enum class ExportFormat(val displayName: String, val extension: String, val mimeType: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png")
}

data class ExportOptions(
    val format: ExportFormat = ExportFormat.JPEG,
    val quality: Int = 92,
    val stripExif: Boolean = true
)

data class PrivacyAuditResult(
    val declaredPermissions: List<String>,
    val hasInternetPermission: Boolean,
    val hasNetworkStatePermission: Boolean,
    val hasCameraPermission: Boolean,
    val isZeroNetworkVerified: Boolean,
    val tempCacheBytes: Long
)
