package com.litemark.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import com.litemark.app.domain.PrivacyAudit
import com.litemark.app.ui.AddTemplateDialog
import com.litemark.app.ui.EditorScreen
import com.litemark.app.ui.EditorViewModel
import com.litemark.app.ui.HomeScreen
import com.litemark.app.ui.ManageTemplatesDialog
import com.litemark.app.ui.PrivacyAuditSheet
import com.litemark.app.ui.theme.LiteMarkTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()
    private var pendingCameraFile: File? = null
    private var pendingCameraUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            LiteMarkTheme {
                val uiState by viewModel.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()

                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        viewModel.loadImageFromUri(uri)
                    }
                }

                val takePictureLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.TakePicture()
                ) { success ->
                    val capturedUri = pendingCameraUri
                    val capturedFile = pendingCameraFile
                    if (success && capturedUri != null && capturedFile != null && capturedFile.length() > 0L) {
                        viewModel.loadImageFromUri(capturedUri)
                    } else {
                        capturedFile?.delete()
                    }
                    pendingCameraUri = null
                    pendingCameraFile = null
                }

                val launchPickPhoto = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }

                val launchCamera: () -> Unit = {
                    runCatching {
                        val cameraDir = PrivacyAudit.getCameraTempDir(cacheDir)
                        val file = File(cameraDir, "capture_${System.currentTimeMillis()}.jpg")
                        val uri = FileProvider.getUriForFile(
                            this,
                            "${packageName}.fileprovider",
                            file
                        )
                        pendingCameraFile = file
                        pendingCameraUri = uri
                        takePictureLauncher.launch(uri)
                    }.onFailure {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("无法调起系统相机")
                        }
                    }
                }

                LaunchedEffect(uiState.errorMessage, uiState.infoMessage) {
                    val msg = uiState.errorMessage ?: uiState.infoMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearMessages()
                    }
                }

                BackHandler(enabled = uiState.isInEditor) {
                    viewModel.navigateHome()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (uiState.isInEditor) {
                        EditorScreen(
                            uiState = uiState,
                            onBack = viewModel::navigateHome,
                            onSelectTab = viewModel::selectTab,
                            onUpdateWatermark = viewModel::updateWatermarkConfig,
                            onApplyTemplate = { viewModel.applyTemplate(it, showPickHintIfHome = false) },
                            onOpenAddTemplate = { viewModel.openAddTemplateDialog(true) },
                            onSetRedactionMode = viewModel::setRedactionMode,
                            onSetBrushSize = viewModel::setBrushSizeRatio,
                            onCommitStroke = viewModel::commitStroke,
                            onUndo = viewModel::undoStroke,
                            onRedo = viewModel::redoStroke,
                            onClearStrokes = viewModel::clearAllStrokes,
                            onSetExportFormat = viewModel::setExportFormat,
                            onSetExportQuality = viewModel::setExportQuality,
                            onSetStripExif = viewModel::setStripExif,
                            onOpenPrivacySheet = { viewModel.openPrivacySheet(true) },
                            onExport = viewModel::exportImage,
                            onShareExported = {
                                val info = uiState.exportSuccess
                                if (info != null) {
                                    shareImage(info.result.shareUri, uiState.exportOptions.format.mimeType)
                                }
                            },
                            onDismissExportDialog = viewModel::dismissExportDialog,
                            onClearCanvasAndCache = { viewModel.clearCanvasAndCache(returnHome = true) }
                        )
                    } else {
                        HomeScreen(
                            uiState = uiState,
                            onPickPhoto = launchPickPhoto,
                            onTakePhoto = launchCamera,
                            onTryDemo = viewModel::loadDemoCard,
                            onOpenPrivacySheet = { viewModel.openPrivacySheet(true) },
                            onSelectTemplate = { viewModel.applyTemplate(it, showPickHintIfHome = true) },
                            onManageTemplates = { viewModel.openManageTemplatesDialog(true) }
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                    )
                }

                if (uiState.showPrivacySheet) {
                    PrivacyAuditSheet(
                        audit = uiState.privacyAudit,
                        onClearCache = viewModel::clearCacheOnly,
                        onDismiss = { viewModel.openPrivacySheet(false) }
                    )
                }

                if (uiState.showAddTemplateDialog) {
                    AddTemplateDialog(
                        previewText = uiState.watermarkConfig.text,
                        onConfirm = viewModel::saveCurrentAsTemplate,
                        onDismiss = { viewModel.openAddTemplateDialog(false) }
                    )
                }

                if (uiState.showManageTemplatesDialog) {
                    ManageTemplatesDialog(
                        templates = uiState.templates,
                        onSelect = { viewModel.applyTemplate(it, showPickHintIfHome = !uiState.isInEditor) },
                        onDeleteCustom = viewModel::deleteCustomTemplate,
                        onAddCurrent = { viewModel.openAddTemplateDialog(true) },
                        onDismiss = { viewModel.openManageTemplatesDialog(false) }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            PrivacyAudit.clearTempCache(cacheDir)
        }
    }

    private fun shareImage(uri: Uri, mimeType: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "分享已保护证件照"))
    }
}
