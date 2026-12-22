package com.litemark.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.litemark.app.data.ImageExporter
import com.litemark.app.domain.CoordinateMapper
import com.litemark.app.domain.WatermarkRenderer
import com.litemark.app.model.ExportFormat
import com.litemark.app.model.NormalizedPoint
import com.litemark.app.model.RedactionMode
import com.litemark.app.model.RedactionStroke
import com.litemark.app.model.WatermarkConfig
import com.litemark.app.model.WatermarkLayout
import com.litemark.app.model.WatermarkPresetColors
import com.litemark.app.model.WatermarkTemplate
import com.litemark.app.ui.theme.LiteMarkColors
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    onBack: () -> Unit,
    onSelectTab: (EditorTab) -> Unit,
    onUpdateWatermark: ((WatermarkConfig) -> WatermarkConfig) -> Unit,
    onApplyTemplate: (WatermarkTemplate) -> Unit,
    onOpenAddTemplate: () -> Unit,
    onSetRedactionMode: (RedactionMode) -> Unit,
    onSetBrushSize: (Float) -> Unit,
    onCommitStroke: (RedactionStroke) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearStrokes: () -> Unit,
    onSetExportFormat: (ExportFormat) -> Unit,
    onSetExportQuality: (Int) -> Unit,
    onSetStripExif: (Boolean) -> Unit,
    onOpenPrivacySheet: () -> Unit,
    onExport: () -> Unit,
    onShareExported: () -> Unit,
    onDismissExportDialog: () -> Unit,
    onClearCanvasAndCache: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 顶部工具栏
        EditorTopBar(
            sensitiveCount = uiState.exifReport.sensitiveCount,
            canUndo = uiState.canUndo,
            canRedo = uiState.canRedo,
            isExporting = uiState.isExporting,
            onBack = onBack,
            onBadgeClick = { onSelectTab(EditorTab.PRIVACY) },
            onUndo = onUndo,
            onRedo = onRedo,
            onExport = onExport
        )

        // 中央沉浸画布区
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFF0F172A))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewBitmap = uiState.redactedPreviewBitmap ?: uiState.sourceBitmap
            if (previewBitmap != null) {
                ImageEditorCanvas(
                    bitmap = previewBitmap,
                    watermarkConfig = uiState.watermarkConfig,
                    dateText = uiState.todayDateText,
                    isRedactMode = uiState.activeTab == EditorTab.REDACT,
                    activeRedactionMode = uiState.activeRedactionMode,
                    brushSizeRatio = uiState.brushSizeRatio,
                    onCommitStroke = onCommitStroke
                )
            }

            // 顶部悬浮操作提示
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.56f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                Text(
                    text = if (uiState.activeTab == EditorTab.REDACT) {
                        "手指在敏感区域涂抹即可${uiState.activeRedactionMode.displayName}"
                    } else {
                        "双指缩放查看细节 · 双击复原"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            if (uiState.isUpdatingRedaction) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Text("处理脱敏中", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }

        // 底部 3 页签控制面板
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                TabRow(
                    selectedTabIndex = uiState.activeTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    EditorTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            EditorTab.WATERMARK -> Icons.Outlined.WaterDrop
                            EditorTab.REDACT -> Icons.Outlined.AutoFixHigh
                            EditorTab.PRIVACY -> Icons.Outlined.Shield
                        }
                        val label = if (tab == EditorTab.PRIVACY && uiState.exifReport.sensitiveCount > 0) {
                            "${tab.displayName}(${uiState.exifReport.sensitiveCount})"
                        } else {
                            tab.displayName
                        }
                        Tab(
                            selected = uiState.activeTab == tab,
                            onClick = { onSelectTab(tab) },
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(label, fontWeight = FontWeight.Medium)
                                }
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(312.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    when (uiState.activeTab) {
                        EditorTab.WATERMARK -> WatermarkControlPanel(
                            config = uiState.watermarkConfig,
                            templates = uiState.templates,
                            onUpdate = onUpdateWatermark,
                            onApplyTemplate = onApplyTemplate,
                            onOpenAddTemplate = onOpenAddTemplate
                        )

                        EditorTab.REDACT -> RedactionControlPanel(
                            activeMode = uiState.activeRedactionMode,
                            brushSizeRatio = uiState.brushSizeRatio,
                            strokeCount = uiState.strokes.size,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            onSelectMode = onSetRedactionMode,
                            onSetBrushSize = onSetBrushSize,
                            onUndo = onUndo,
                            onRedo = onRedo,
                            onClearAll = onClearStrokes
                        )

                        EditorTab.PRIVACY -> PrivacyControlPanel(
                            uiState = uiState,
                            onSetStripExif = onSetStripExif,
                            onSetFormat = onSetExportFormat,
                            onSetQuality = onSetExportQuality,
                            onOpenPrivacySheet = onOpenPrivacySheet
                        )
                    }
                }
            }
        }
    }

    // 导出成功弹窗
    uiState.exportSuccess?.let { info ->
        ExportSuccessDialog(
            info = info,
            onShare = onShareExported,
            onKeepEditing = onDismissExportDialog,
            onClearCanvas = onClearCanvasAndCache
        )
    }
}

@Composable
private fun EditorTopBar(
    sensitiveCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    isExporting: Boolean,
    onBack: () -> Unit,
    onBadgeClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExport: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
            }

            // EXIF 隐私状态徽章
            Surface(
                shape = CircleShape,
                color = if (sensitiveCount > 0) LiteMarkColors.WarningAmberSoft else LiteMarkColors.PrivacyGreenSoft,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onBadgeClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (sensitiveCount > 0) Icons.Outlined.PrivacyTip else Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (sensitiveCount > 0) LiteMarkColors.WarningAmber else LiteMarkColors.PrivacyGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (sensitiveCount > 0) "含 $sensitiveCount 项隐私" else "无 EXIF 隐私",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (sensitiveCount > 0) Color(0xFF92400E) else Color(0xFF065F46),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(onClick = onUndo, enabled = canUndo) {
                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "撤销")
            }
            IconButton(onClick = onRedo, enabled = canRedo) {
                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "重做")
            }

            Button(
                onClick = onExport,
                enabled = !isExporting,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp)
            ) {
                if (isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("导出", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ImageEditorCanvas(
    bitmap: Bitmap,
    watermarkConfig: WatermarkConfig,
    dateText: String,
    isRedactMode: Boolean,
    activeRedactionMode: RedactionMode,
    brushSizeRatio: Float,
    onCommitStroke: (RedactionStroke) -> Unit
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        if (!isRedactMode) {
            val newScale = (scale * zoomChange).coerceIn(1f, 4f)
            scale = newScale
            offset = if (newScale > 1.01f) offset + panChange else Offset.Zero
        }
    }

    val modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        .pointerInput(isRedactMode) {
            if (!isRedactMode) {
                detectTapGestures(
                    onDoubleTap = {
                        scale = 1f
                        offset = Offset.Zero
                    }
                )
            }
        }
        .let { base ->
            if (!isRedactMode) {
                base.transformable(state = transformState)
            } else {
                base
                    .pointerInput(bitmap, activeRedactionMode, brushSizeRatio) {
                        detectTapGestures { tapOffset ->
                            val pt = CoordinateMapper.viewToNormalized(
                                viewX = tapOffset.x,
                                viewY = tapOffset.y,
                                viewportWidth = size.width.toFloat(),
                                viewportHeight = size.height.toFloat(),
                                imageWidth = bitmap.width,
                                imageHeight = bitmap.height
                            )
                            if (pt != null) {
                                onCommitStroke(
                                    RedactionStroke(
                                        points = listOf(pt),
                                        mode = activeRedactionMode,
                                        brushSizeRatio = brushSizeRatio
                                    )
                                )
                            }
                        }
                    }
                    .pointerInput(bitmap, activeRedactionMode, brushSizeRatio) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                activePoints.clear()
                                val pt = CoordinateMapper.viewToNormalized(
                                    viewX = startOffset.x,
                                    viewY = startOffset.y,
                                    viewportWidth = size.width.toFloat(),
                                    viewportHeight = size.height.toFloat(),
                                    imageWidth = bitmap.width,
                                    imageHeight = bitmap.height
                                )
                                if (pt != null) {
                                    activePoints.add(pt)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (activePoints.isNotEmpty()) {
                                    val pt = CoordinateMapper.viewToNormalizedClamped(
                                        viewX = change.position.x,
                                        viewY = change.position.y,
                                        viewportWidth = size.width.toFloat(),
                                        viewportHeight = size.height.toFloat(),
                                        imageWidth = bitmap.width,
                                        imageHeight = bitmap.height
                                    )
                                    activePoints.add(pt)
                                }
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    onCommitStroke(
                                        RedactionStroke(
                                            points = activePoints.toList(),
                                            mode = activeRedactionMode,
                                            brushSizeRatio = brushSizeRatio
                                        )
                                    )
                                }
                                activePoints.clear()
                            },
                            onDragCancel = {
                                activePoints.clear()
                            }
                        )
                    }
            }
        }

    Canvas(modifier = modifier) {
        val rect = CoordinateMapper.computeFitRect(
            viewportWidth = size.width,
            viewportHeight = size.height,
            imageWidth = bitmap.width,
            imageHeight = bitmap.height
        )
        if (rect.width <= 0f || rect.height <= 0f) return@Canvas

        // 1. 底层脱敏图
        drawImage(
            image = imageBitmap,
            dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
            dstSize = IntSize(rect.width.roundToInt(), rect.height.roundToInt())
        )

        // 2. 表层实时水印（与导出共享同一 WatermarkRenderer 入口，100% 所见即所得）
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.save()
            native.translate(rect.left, rect.top)
            native.clipRect(0f, 0f, rect.width, rect.height)
            WatermarkRenderer.drawWatermarkOnCanvas(
                canvas = native,
                width = rect.width.roundToInt(),
                height = rect.height.roundToInt(),
                config = watermarkConfig,
                currentDateText = dateText
            )
            native.restore()
        }

        // 3. 当前正在涂抹的实时高亮笔触预览
        if (activePoints.isNotEmpty()) {
            val strokePx = (brushSizeRatio * min(rect.width, rect.height)).coerceAtLeast(10f)
            val previewColor = when (activeRedactionMode) {
                RedactionMode.MOSAIC -> LiteMarkColors.MintLight.copy(alpha = 0.65f)
                RedactionMode.BLUR -> Color(0xFF93C5FD).copy(alpha = 0.65f)
                RedactionMode.SOLID_BLACK -> Color(0xFF111827).copy(alpha = 0.85f)
            }
            if (activePoints.size == 1) {
                val (cx, cy) = CoordinateMapper.normalizedToView(activePoints[0], rect)
                drawCircle(color = previewColor, radius = strokePx / 2f, center = Offset(cx, cy))
            } else {
                val path = Path()
                val (sx, sy) = CoordinateMapper.normalizedToView(activePoints[0], rect)
                path.moveTo(sx, sy)
                for (i in 1 until activePoints.size) {
                    val (px, py) = CoordinateMapper.normalizedToView(activePoints[i], rect)
                    path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = previewColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun WatermarkControlPanel(
    config: WatermarkConfig,
    templates: List<WatermarkTemplate>,
    onUpdate: ((WatermarkConfig) -> WatermarkConfig) -> Unit,
    onApplyTemplate: (WatermarkTemplate) -> Unit,
    onOpenAddTemplate: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 水印文案输入
        OutlinedTextField(
            value = config.text,
            onValueChange = { text -> onUpdate { it.copy(text = text) } },
            label = { Text("水印文案（支持换行）") },
            maxLines = 2,
            shape = RoundedCornerShape(12.dp),
            trailingIcon = {
                if (config.text.isNotEmpty()) {
                    IconButton(onClick = { onUpdate { it.copy(text = "") } }) {
                        Icon(Icons.Outlined.Clear, contentDescription = "清空文案")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // 快捷模板横滑 Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = onOpenAddTemplate,
                label = { Text("存为模板") },
                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            templates.forEach { tpl ->
                val selected = config.text == tpl.text
                FilterChip(
                    selected = selected,
                    onClick = { onApplyTemplate(tpl) },
                    label = { Text(tpl.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        // 3 种防盗排版切换
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            WatermarkLayout.entries.forEachIndexed { index, layout ->
                SegmentedButton(
                    selected = config.layout == layout,
                    onClick = { onUpdate { it.copy(layout = layout) } },
                    shape = SegmentedButtonDefaults.itemShape(index, WatermarkLayout.entries.size),
                    label = { Text(layout.shortName) }
                )
            }
        }

        // 7 色圆点色板
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("颜色", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WatermarkPresetColors.all.forEach { option ->
                    val selected = config.colorArgb == option.argb
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(option.argb))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) LiteMarkColors.Celadon else Color(0xFFCBD5E1),
                                shape = CircleShape
                            )
                            .clickable { onUpdate { it.copy(colorArgb = option.argb) } },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = option.name,
                                tint = if (option.argb == WatermarkPresetColors.PureWhite.argb) {
                                    LiteMarkColors.Ink
                                } else {
                                    Color.White
                                },
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // 开关行：自动附今日日期 & 防融底描边
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("附带今日日期", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.includeDate,
                    onCheckedChange = { checked -> onUpdate { it.copy(includeDate = checked) } }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("防融底描边", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.enableContrastOutline,
                    onCheckedChange = { checked -> onUpdate { it.copy(enableContrastOutline = checked) } }
                )
            }
        }

        // 参数滑块
        LabeledSlider(
            label = "字号",
            valueText = "${config.fontSizeSp.roundToInt()} sp",
            value = config.fontSizeSp,
            valueRange = 18f..72f,
            onValueChange = { v -> onUpdate { it.copy(fontSizeSp = v) } }
        )
        LabeledSlider(
            label = "不透明度",
            valueText = "${(config.opacity * 100).roundToInt()}%",
            value = config.opacity,
            valueRange = 0.12f..0.95f,
            onValueChange = { v -> onUpdate { it.copy(opacity = v) } }
        )
        LabeledSlider(
            label = "旋转角度",
            valueText = "${config.rotationDegrees.roundToInt()}°",
            value = config.rotationDegrees,
            valueRange = -60f..60f,
            onValueChange = { v -> onUpdate { it.copy(rotationDegrees = v) } }
        )
        if (config.layout == WatermarkLayout.TILED_DIAGONAL) {
            LabeledSlider(
                label = "平铺间距",
                valueText = "%.1fx".format(config.spacingFactor),
                value = config.spacingFactor,
                valueRange = 0.9f..2.6f,
                onValueChange = { v -> onUpdate { it.copy(spacingFactor = v) } }
            )
        }
    }
}

@Composable
private fun RedactionControlPanel(
    activeMode: RedactionMode,
    brushSizeRatio: Float,
    strokeCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelectMode: (RedactionMode) -> Unit,
    onSetBrushSize: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "选择脱敏方式（导出时永久摧毁底层像素）",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RedactionMode.entries.forEach { mode ->
                val selected = activeMode == mode
                val icon = when (mode) {
                    RedactionMode.MOSAIC -> Icons.Outlined.GridOn
                    RedactionMode.BLUR -> Icons.Outlined.BlurOn
                    RedactionMode.SOLID_BLACK -> Icons.Outlined.Square
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectMode(mode) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = mode.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        LabeledSlider(
            label = "画笔粗细",
            valueText = "${(brushSizeRatio * 100).roundToInt()}%",
            value = brushSizeRatio,
            valueRange = 0.02f..0.11f,
            onValueChange = onSetBrushSize
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Brush, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                text = "已涂抹 $strokeCount 笔",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onUndo, enabled = canUndo, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text("撤销")
            }
            OutlinedButton(onClick = onRedo, enabled = canRedo, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                Text("重做")
            }
            TextButton(onClick = onClearAll, enabled = strokeCount > 0) {
                Text("清空", color = if (strokeCount > 0) LiteMarkColors.DangerRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PrivacyControlPanel(
    uiState: EditorUiState,
    onSetStripExif: (Boolean) -> Unit,
    onSetFormat: (ExportFormat) -> Unit,
    onSetQuality: (Int) -> Unit,
    onOpenPrivacySheet: () -> Unit
) {
    val report = uiState.exifReport
    val options = uiState.exportOptions

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // EXIF 剥离总开关
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (options.stripExif) LiteMarkColors.PrivacyGreenSoft.copy(alpha = 0.55f) else LiteMarkColors.WarningAmberSoft.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "导出时自动剥离 EXIF 隐私元数据",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (report.sensitiveCount > 0) {
                            "已检出 ${report.sensitiveCount} 项隐藏信息${if (report.isDemoSimulated) "（演示模拟）" else ""}"
                        } else {
                            "当前照片未发现敏感 EXIF 标签"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = options.stripExif, onCheckedChange = onSetStripExif)
            }
        }

        // 检测到的 EXIF 字段清单
        if (report.fields.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.fields.forEachIndexed { idx, field ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(field.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = field.value,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 12.dp)
                            )
                        }
                        if (idx < report.fields.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // 导出格式与画质
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("导出格式", style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow {
                ExportFormat.entries.forEachIndexed { idx, fmt ->
                    SegmentedButton(
                        selected = options.format == fmt,
                        onClick = { onSetFormat(fmt) },
                        shape = SegmentedButtonDefaults.itemShape(idx, ExportFormat.entries.size),
                        label = { Text(fmt.displayName) }
                    )
                }
            }
        }

        if (options.format == ExportFormat.JPEG) {
            LabeledSlider(
                label = "JPEG 画质",
                valueText = "${options.quality}%",
                value = options.quality.toFloat(),
                valueRange = 70f..100f,
                onValueChange = { onSetQuality(it.roundToInt()) }
            )
        }

        OutlinedButton(
            onClick = onOpenPrivacySheet,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.WifiOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = LiteMarkColors.PrivacyGreen)
            Spacer(modifier = Modifier.width(6.dp))
            Text("查看 App 零网络权限实时自检")
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun ExportSuccessDialog(
    info: ExportSuccessInfo,
    onShare: () -> Unit,
    onKeepEditing: () -> Unit,
    onClearCanvas: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        icon = {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = LiteMarkColors.PrivacyGreen,
                modifier = Modifier.size(36.dp)
            )
        },
        title = { Text("已安全保存至相册") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "路径：${info.result.displayPath}\n大小：${ImageExporter.formatFileSize(info.result.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = LiteMarkColors.PrivacyGreenSoft
                ) {
                    Text(
                        text = if (info.exifStripped && info.strippedExifCount > 0) {
                            "已自动剥离 ${info.strippedExifCount} 项 EXIF 隐私信息${if (info.hadGps) "（含 GPS 定位）" else ""}"
                        } else if (info.exifStripped) {
                            "已重新编码为纯净图像，无敏感 EXIF 残留"
                        } else {
                            "导出完成（未开启 EXIF 清理提示）"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFF065F46),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = LiteMarkColors.Celadon)
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("立即分享")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onKeepEditing) {
                    Text("继续编辑")
                }
                TextButton(onClick = onClearCanvas) {
                    Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp), tint = LiteMarkColors.DangerRed)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("清空缓存", color = LiteMarkColors.DangerRed)
                }
            }
        }
    )
}
