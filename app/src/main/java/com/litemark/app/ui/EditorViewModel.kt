package com.litemark.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.litemark.app.data.ExportResult
import com.litemark.app.data.ImageExporter
import com.litemark.app.data.TemplateRepository
import com.litemark.app.domain.DemoCardGenerator
import com.litemark.app.domain.ExifPrivacyManager
import com.litemark.app.domain.PrivacyAudit
import com.litemark.app.domain.RedactionRenderer
import com.litemark.app.model.ExifScanReport
import com.litemark.app.model.ExportFormat
import com.litemark.app.model.ExportOptions
import com.litemark.app.model.PrivacyAuditResult
import com.litemark.app.model.RedactionMode
import com.litemark.app.model.RedactionStroke
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class EditorTab(val displayName: String) {
    WATERMARK("水印"),
    REDACT("脱敏"),
    PRIVACY("隐私")
}

data class ExportSuccessInfo(
    val result: ExportResult,
    val strippedExifCount: Int,
    val hadGps: Boolean,
    val exifStripped: Boolean
)

data class EditorUiState(
    val isInEditor: Boolean = false,
    val activeTab: EditorTab = EditorTab.WATERMARK,
    val isLoadingImage: Boolean = false,
    val isExporting: Boolean = false,
    val isUpdatingRedaction: Boolean = false,
    val sourceBitmap: Bitmap? = null,
    val redactedPreviewBitmap: Bitmap? = null,
    val isDemoImage: Boolean = false,
    val exifReport: ExifScanReport = ExifScanReport.Empty,
    val watermarkConfig: WatermarkConfig = WatermarkConfig(),
    val templates: List<WatermarkTemplate> = TemplateRepository.builtInTemplates,
    val activeRedactionMode: RedactionMode = RedactionMode.MOSAIC,
    val brushSizeRatio: Float = 0.045f,
    val strokes: List<RedactionStroke> = emptyList(),
    val redoStack: List<RedactionStroke> = emptyList(),
    val exportOptions: ExportOptions = ExportOptions(),
    val privacyAudit: PrivacyAuditResult? = null,
    val showPrivacySheet: Boolean = false,
    val showAddTemplateDialog: Boolean = false,
    val showManageTemplatesDialog: Boolean = false,
    val exportSuccess: ExportSuccessInfo? = null,
    val pendingTemplateHint: String? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val todayDateText: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
) {
    val canUndo: Boolean get() = strokes.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TemplateRepository(application)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var saveConfigJob: Job? = null
    private var redactionJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = repository.loadLastConfig()
            _uiState.update { it.copy(watermarkConfig = saved) }
        }
        viewModelScope.launch {
            repository.allTemplatesFlow.collect { list ->
                _uiState.update { it.copy(templates = list) }
            }
        }
        refreshPrivacyAudit()
    }

    fun refreshPrivacyAudit() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                PrivacyAudit.inspect(getApplication())
            }
            _uiState.update { it.copy(privacyAudit = result) }
        }
    }

    fun openPrivacySheet(show: Boolean) {
        if (show) refreshPrivacyAudit()
        _uiState.update { it.copy(showPrivacySheet = show) }
    }

    fun openAddTemplateDialog(show: Boolean) {
        _uiState.update { it.copy(showAddTemplateDialog = show) }
    }

    fun openManageTemplatesDialog(show: Boolean) {
        _uiState.update { it.copy(showManageTemplatesDialog = show) }
    }

    fun selectTab(tab: EditorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun loadImageFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true, errorMessage = null) }
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    ExifPrivacyManager.decodeNormalizedBitmap(
                        contentResolver = getApplication<Application>().contentResolver,
                        uri = uri
                    )
                }.getOrNull()
            }

            if (decoded == null) {
                _uiState.update {
                    it.copy(
                        isLoadingImage = false,
                        errorMessage = "无法读取该图片，请换一张重试"
                    )
                }
                return@launch
            }

            val (bitmap, report) = decoded
            _uiState.update {
                it.copy(
                    isInEditor = true,
                    activeTab = EditorTab.WATERMARK,
                    isLoadingImage = false,
                    sourceBitmap = bitmap,
                    redactedPreviewBitmap = bitmap,
                    isDemoImage = false,
                    exifReport = report,
                    strokes = emptyList(),
                    redoStack = emptyList(),
                    pendingTemplateHint = null,
                    exportSuccess = null
                )
            }
            refreshPrivacyAudit()
        }
    }

    fun loadDemoCard() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingImage = true) }
            val (demoBitmap, demoReport) = withContext(Dispatchers.Default) {
                DemoCardGenerator.generateDemoIdCard() to DemoCardGenerator.generateDemoExifReport()
            }
            _uiState.update {
                it.copy(
                    isInEditor = true,
                    activeTab = EditorTab.WATERMARK,
                    isLoadingImage = false,
                    sourceBitmap = demoBitmap,
                    redactedPreviewBitmap = demoBitmap,
                    isDemoImage = true,
                    exifReport = demoReport,
                    strokes = emptyList(),
                    redoStack = emptyList(),
                    pendingTemplateHint = null,
                    exportSuccess = null,
                    infoMessage = "已加载纯本地生成的演示证件照"
                )
            }
        }
    }

    fun applyTemplate(template: WatermarkTemplate, showPickHintIfHome: Boolean = false) {
        updateWatermarkConfig {
            it.copy(
                text = template.text,
                layout = template.layout,
                colorArgb = template.colorArgb
            )
        }
        if (showPickHintIfHome && !_uiState.value.isInEditor) {
            _uiState.update {
                it.copy(
                    pendingTemplateHint = template.title,
                    infoMessage = "已选中「${template.title}」预设，请选择或拍摄证件照"
                )
            }
        }
    }

    fun updateWatermarkConfig(transform: (WatermarkConfig) -> WatermarkConfig) {
        val updated = transform(_uiState.value.watermarkConfig)
        _uiState.update { it.copy(watermarkConfig = updated) }
        saveConfigJob?.cancel()
        saveConfigJob = viewModelScope.launch {
            delay(350)
            repository.saveLastConfig(updated)
        }
    }

    fun saveCurrentAsTemplate(title: String) {
        val trimmedTitle = title.trim()
        val current = _uiState.value.watermarkConfig
        if (trimmedTitle.isEmpty() || current.text.isBlank()) {
            _uiState.update { it.copy(errorMessage = "模板名称和水印文案不能为空") }
            return
        }
        viewModelScope.launch {
            repository.addCustomTemplate(
                WatermarkTemplate(
                    title = trimmedTitle,
                    text = current.text.trim(),
                    layout = current.layout,
                    colorArgb = current.colorArgb,
                    isCustom = true
                )
            )
            _uiState.update {
                it.copy(
                    showAddTemplateDialog = false,
                    infoMessage = "已保存自定义模板「$trimmedTitle」"
                )
            }
        }
    }

    fun deleteCustomTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteCustomTemplate(id)
            _uiState.update { it.copy(infoMessage = "已删除自定义模板") }
        }
    }

    fun setRedactionMode(mode: RedactionMode) {
        _uiState.update { it.copy(activeRedactionMode = mode) }
    }

    fun setBrushSizeRatio(ratio: Float) {
        _uiState.update { it.copy(brushSizeRatio = ratio.coerceIn(0.02f, 0.12f)) }
    }

    fun commitStroke(stroke: RedactionStroke) {
        if (stroke.points.isEmpty()) return
        val newStrokes = _uiState.value.strokes + stroke
        _uiState.update {
            it.copy(strokes = newStrokes, redoStack = emptyList())
        }
        rebuildRedactedPreview(newStrokes)
    }

    fun undoStroke() {
        val state = _uiState.value
        if (state.strokes.isEmpty()) return
        val popped = state.strokes.last()
        val newStrokes = state.strokes.dropLast(1)
        _uiState.update {
            it.copy(strokes = newStrokes, redoStack = it.redoStack + popped)
        }
        rebuildRedactedPreview(newStrokes)
    }

    fun redoStroke() {
        val state = _uiState.value
        if (state.redoStack.isEmpty()) return
        val restored = state.redoStack.last()
        val newStrokes = state.strokes + restored
        _uiState.update {
            it.copy(strokes = newStrokes, redoStack = it.redoStack.dropLast(1))
        }
        rebuildRedactedPreview(newStrokes)
    }

    fun clearAllStrokes() {
        if (_uiState.value.strokes.isEmpty()) return
        _uiState.update { it.copy(strokes = emptyList(), redoStack = emptyList()) }
        rebuildRedactedPreview(emptyList())
    }

    private fun rebuildRedactedPreview(strokes: List<RedactionStroke>) {
        val source = _uiState.value.sourceBitmap ?: return
        redactionJob?.cancel()
        redactionJob = viewModelScope.launch {
            if (strokes.isEmpty()) {
                _uiState.update {
                    it.copy(redactedPreviewBitmap = source, isUpdatingRedaction = false)
                }
                return@launch
            }
            _uiState.update { it.copy(isUpdatingRedaction = true) }
            val preview = withContext(Dispatchers.Default) {
                RedactionRenderer.applyRedactions(source, strokes)
            }
            _uiState.update {
                it.copy(redactedPreviewBitmap = preview, isUpdatingRedaction = false)
            }
        }
    }

    fun setExportFormat(format: ExportFormat) {
        _uiState.update { it.copy(exportOptions = it.exportOptions.copy(format = format)) }
    }

    fun setExportQuality(quality: Int) {
        _uiState.update {
            it.copy(exportOptions = it.exportOptions.copy(quality = quality.coerceIn(70, 100)))
        }
    }

    fun setStripExif(enabled: Boolean) {
        _uiState.update { it.copy(exportOptions = it.exportOptions.copy(stripExif = enabled)) }
    }

    fun exportImage() {
        val state = _uiState.value
        val source = state.sourceBitmap ?: return
        if (state.isExporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            val exportOutcome = withContext(Dispatchers.IO) {
                runCatching {
                    val finalBitmap = RedactionRenderer.composeFinalBitmap(
                        source = source,
                        strokes = state.strokes,
                        watermarkConfig = state.watermarkConfig,
                        currentDateText = state.todayDateText
                    )
                    try {
                        ImageExporter.exportToGalleryAndShare(
                            context = getApplication(),
                            bitmap = finalBitmap,
                            options = state.exportOptions
                        )
                    } finally {
                        if (finalBitmap !== source) {
                            finalBitmap.recycle()
                        }
                    }
                }
            }

            exportOutcome.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportSuccess = ExportSuccessInfo(
                            result = result,
                            strippedExifCount = if (state.exportOptions.stripExif) {
                                state.exifReport.sensitiveCount
                            } else {
                                0
                            },
                            hadGps = state.exifReport.hasGps,
                            exifStripped = state.exportOptions.stripExif
                        )
                    )
                }
                refreshPrivacyAudit()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        errorMessage = "导出失败：${err.localizedMessage ?: "未知错误"}"
                    )
                }
            }
        }
    }

    fun dismissExportDialog() {
        _uiState.update { it.copy(exportSuccess = null) }
    }

    fun clearCanvasAndCache(returnHome: Boolean = true) {
        viewModelScope.launch {
            redactionJob?.cancel()
            val cleared = withContext(Dispatchers.IO) {
                PrivacyAudit.clearTempCache(getApplication<Application>().cacheDir)
            }
            _uiState.update {
                it.copy(
                    isInEditor = !returnHome && it.isInEditor,
                    sourceBitmap = null,
                    redactedPreviewBitmap = null,
                    isDemoImage = false,
                    exifReport = ExifScanReport.Empty,
                    strokes = emptyList(),
                    redoStack = emptyList(),
                    exportSuccess = null,
                    infoMessage = if (cleared > 0L) {
                        "已清空画布并销毁 ${ImageExporter.formatFileSize(cleared)} 临时缓存"
                    } else {
                        "已清空画布，本地无原图残留"
                    }
                )
            }
            refreshPrivacyAudit()
        }
    }

    fun clearCacheOnly() {
        viewModelScope.launch {
            val cleared = withContext(Dispatchers.IO) {
                PrivacyAudit.clearTempCache(getApplication<Application>().cacheDir)
            }
            refreshPrivacyAudit()
            _uiState.update {
                it.copy(
                    infoMessage = if (cleared > 0L) {
                        "已清理 ${ImageExporter.formatFileSize(cleared)} 临时缓存"
                    } else {
                        "当前没有临时缓存文件"
                    }
                )
            }
        }
    }

    fun navigateHome() {
        _uiState.update {
            it.copy(
                isInEditor = false,
                exportSuccess = null
            )
        }
    }
}
