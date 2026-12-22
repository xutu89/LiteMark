import AppKit
import SwiftUI
import UniformTypeIdentifiers

private enum BrandPalette {
    static let celadon = Color(red: 15/255, green: 118/255, blue: 110/255)
    static let celadonDark = Color(red: 17/255, green: 94/255, blue: 89/255)
    static let privacyGreen = Color(red: 5/255, green: 150/255, blue: 105/255)
    static let privacyGreenSoft = Color(red: 209/255, green: 250/255, blue: 229/255)
    static let warningAmber = Color(red: 217/255, green: 119/255, blue: 6/255)
    static let warningAmberSoft = Color(red: 254/255, green: 243/255, blue: 199/255)
    static let canvasBg = Color(red: 15/255, green: 23/255, blue: 42/255)
    static let mintLight = Color(red: 94/255, green: 234/255, blue: 212/255)
}

public struct ContentView: View {
    @ObservedObject var state: AppState

    public init(state: AppState) {
        self.state = state
    }

    public var body: some View {
        VStack(spacing: 0) {
            TopToolbarView(state: state)
            Divider()
            HStack(spacing: 0) {
                WorkspaceCanvasArea(state: state)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                Divider()
                InspectorPanelView(state: state)
                    .frame(width: 336)
                    .frame(maxHeight: .infinity)
            }
        }
        .background(Color(NSColor.windowBackgroundColor))
        .onDrop(of: [.fileURL, .image], isTargeted: $state.isDropTargeted) { providers in
            handleDrop(providers: providers)
        }
        .overlay(alignment: .bottom) {
            if let message = state.toastMessage {
                Text(message)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundColor(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(Capsule().fill(Color.black.opacity(0.82)))
                    .padding(.bottom, 18)
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
            }
        }
        .animation(.easeInOut(duration: 0.2), value: state.toastMessage)
        .sheet(isPresented: $state.showPrivacySheet) {
            MacPrivacyAuditSheet(audit: state.privacyAudit)
        }
        .sheet(isPresented: $state.showAddTemplateSheet) {
            AddTemplateSheet(state: state)
        }
        .sheet(isPresented: $state.showManageTemplatesSheet) {
            ManageTemplatesSheet(state: state)
        }
    }

    private func handleDrop(providers: [NSItemProvider]) -> Bool {
        guard let provider = providers.first else { return false }
        if provider.hasItemConformingToTypeIdentifier(UTType.fileURL.identifier) {
            provider.loadItem(forTypeIdentifier: UTType.fileURL.identifier, options: nil) { item, _ in
                if let data = item as? Data, let url = URL(dataRepresentation: data, relativeTo: nil) {
                    Task { @MainActor in state.loadImage(from: url) }
                } else if let url = item as? URL {
                    Task { @MainActor in state.loadImage(from: url) }
                }
            }
            return true
        }
        if provider.hasItemConformingToTypeIdentifier(UTType.image.identifier) {
            provider.loadDataRepresentation(forTypeIdentifier: UTType.image.identifier) { data, _ in
                if let data {
                    Task { @MainActor in state.loadImageData(data, displayName: "拖入图片") }
                }
            }
            return true
        }
        return false
    }
}

private struct TopToolbarView: View {
    @ObservedObject var state: AppState

    var body: some View {
        HStack(spacing: 12) {
            if state.isInEditor {
                Button {
                    state.navigateHome()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "arrow.left")
                            .font(.system(size: 13, weight: .bold))
                        Text("返回首页")
                            .font(.system(size: 13, weight: .bold))
                    }
                    .foregroundColor(.white)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(
                        RoundedRectangle(cornerRadius: 9, style: .continuous)
                            .fill(Color(red: 15/255, green: 23/255, blue: 42/255))
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 9, style: .continuous)
                            .stroke(BrandPalette.celadon, lineWidth: 1.5)
                    )
                }
                .buttonStyle(.plain)
                .onHover { hovering in
                    if hovering { NSCursor.pointingHand.push() } else { NSCursor.pop() }
                }
                .help("返回首页 (⌘[)")
            }

            // 品牌标志
            HStack(spacing: 9) {
                RoundedRectangle(cornerRadius: 9, style: .continuous)
                    .fill(BrandPalette.celadon)
                    .frame(width: 32, height: 32)
                    .overlay(
                        Image(systemName: "shield.lefthalf.filled")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(.white)
                    )
                VStack(alignment: .leading, spacing: 0) {
                    Text("轻水印")
                        .font(.system(size: 15, weight: .bold))
                    Text("LiteMark macOS")
                        .font(.system(size: 10, weight: .medium))
                        .foregroundColor(.secondary)
                }
            }
            .contentShape(Rectangle())
            .onTapGesture {
                if state.isInEditor { state.navigateHome() }
            }

            // 纯离线徽章
            Button {
                state.refreshPrivacyAudit()
                state.showPrivacySheet = true
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "wifi.slash")
                        .font(.system(size: 11, weight: .semibold))
                    Text("纯离线 · 0 网络权限")
                        .font(.system(size: 11, weight: .semibold))
                }
                .foregroundColor(Color(red: 6/255, green: 95/255, blue: 70/255))
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(Capsule().fill(BrandPalette.privacyGreenSoft))
                .overlay(Capsule().stroke(BrandPalette.privacyGreen.opacity(0.28), lineWidth: 1))
            }
            .buttonStyle(.plain)

            // 当前照片 EXIF 状态徽章
            if state.isInEditor && state.hasImage {
                let count = state.exifReport.sensitiveCount
                Button {
                    state.activeTab = .privacy
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: count > 0 ? "exclamationmark.shield.fill" : "checkmark.shield.fill")
                            .font(.system(size: 11))
                        Text(count > 0 ? "含 \(count) 项 EXIF 隐私" : "无敏感 EXIF")
                            .font(.system(size: 11, weight: .semibold))
                    }
                    .foregroundColor(count > 0 ? Color(red: 146/255, green: 64/255, blue: 14/255) : Color(red: 6/255, green: 95/255, blue: 70/255))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(count > 0 ? BrandPalette.warningAmberSoft : BrandPalette.privacyGreenSoft))
                }
                .buttonStyle(.plain)
            }

            Spacer()

            // 工具栏动作按钮
            Button { state.openFilePanel() } label: {
                Label("打开", systemImage: "photo.on.rectangle")
            }
            .help("打开本地图片 (⌘O)")

            Button { state.pasteFromClipboard() } label: {
                Label("粘贴", systemImage: "doc.on.clipboard")
            }
            .help("从剪贴板粘贴图片 (⌘V)")

            if state.isInEditor && state.hasImage {
                Divider().frame(height: 18)

                Button { state.undo() } label: {
                    Image(systemName: "arrow.uturn.backward")
                }
                .disabled(!state.canUndo)
                .help("撤销上一笔脱敏 (⌘Z)")

                Button { state.redo() } label: {
                    Image(systemName: "arrow.uturn.forward")
                }
                .disabled(!state.canRedo)
                .help("重做 (⇧⌘Z)")

                Button { state.copyExportToClipboard() } label: {
                    Label("复制成图", systemImage: "doc.on.doc")
                }
                .help("复制无 EXIF 成图到剪贴板 (⇧⌘C)")

                Button { state.exportToFile() } label: {
                    Label("导出", systemImage: "square.and.arrow.down")
                }
                .buttonStyle(.borderedProminent)
                .tint(BrandPalette.celadon)
                .help("导出纯净图片到硬盘 (⌘S)")
            } else {
                Button { state.loadDemoCard() } label: {
                    Label("演示证件照", systemImage: "sparkles")
                }
                .buttonStyle(.borderedProminent)
                .tint(BrandPalette.celadon)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(Color(NSColor.controlBackgroundColor))
    }
}

private struct WorkspaceCanvasArea: View {
    @ObservedObject var state: AppState

    var body: some View {
        ZStack {
            BrandPalette.canvasBg

            if state.isInEditor, let image = state.redactedImage ?? state.sourceImage {
                VStack(spacing: 0) {
                    // 顶部返回快捷胶囊 + 轻提示胶囊
                    HStack(spacing: 12) {
                        Button {
                            state.navigateHome()
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: "arrow.left")
                                    .font(.system(size: 11, weight: .bold))
                                Text("返回首页")
                                    .font(.system(size: 11, weight: .bold))
                            }
                            .foregroundColor(.white)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 5)
                            .background(Capsule().fill(BrandPalette.celadon.opacity(0.92)))
                            .overlay(Capsule().stroke(Color.white.opacity(0.35), lineWidth: 1))
                        }
                        .buttonStyle(.plain)
                        .onHover { hovering in
                            if hovering { NSCursor.pointingHand.push() } else { NSCursor.pop() }
                        }
                        .help("返回首页 (⌘[)")

                        Spacer()
                        Text(state.activeTab == .redact
                             ? "按住鼠标在敏感区域拖动即可\(state.activeRedactionMode.displayName) · 单击画圆点"
                             : "纯本地实时预览 · 与导出成图 100% 一致")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(.white.opacity(0.88))
                            .padding(.horizontal, 12)
                            .padding(.vertical, 5)
                            .background(Capsule().fill(Color.black.opacity(0.45)))
                        Spacer()
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)

                    NativeCanvasRepresentable(
                        cgImage: image,
                        config: state.watermarkConfig,
                        dateText: state.todayDateText,
                        isRedactMode: state.activeTab == .redact,
                        activeRedactionMode: state.activeRedactionMode,
                        brushSizeRatio: CGFloat(state.brushSizeRatio),
                        zoom: state.canvasZoom,
                        onCommitStroke: { state.commitStroke($0) }
                    )
                    .padding(18)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)

                    // 底部状态栏
                    HStack(spacing: 12) {
                        Text("\(state.sourceDisplayName) · \(image.width)×\(image.height)")
                            .font(.system(size: 11))
                            .foregroundColor(.white.opacity(0.72))
                            .lineLimit(1)

                        if state.isUpdatingRedaction {
                            ProgressView()
                                .controlSize(.small)
                                .scaleEffect(0.7)
                            Text("处理脱敏中")
                                .font(.system(size: 11))
                                .foregroundColor(.white.opacity(0.8))
                        }

                        Spacer()

                        // 缩放控件
                        HStack(spacing: 6) {
                            Button {
                                state.canvasZoom = max(0.75, state.canvasZoom - 0.25)
                            } label: {
                                Image(systemName: "minus.magnifyingglass")
                            }
                            .buttonStyle(.plain)
                            .foregroundColor(.white.opacity(0.8))

                            Text("\(Int(round(state.canvasZoom * 100)))%")
                                .font(.system(size: 11, design: .monospaced))
                                .foregroundColor(.white.opacity(0.85))
                                .frame(width: 42)

                            Button {
                                state.canvasZoom = min(2.5, state.canvasZoom + 0.25)
                            } label: {
                                Image(systemName: "plus.magnifyingglass")
                            }
                            .buttonStyle(.plain)
                            .foregroundColor(.white.opacity(0.8))

                            Button("重置") {
                                state.canvasZoom = 1.0
                            }
                            .buttonStyle(.plain)
                            .font(.system(size: 11))
                            .foregroundColor(BrandPalette.mintLight)
                        }

                        Divider().frame(height: 12).overlay(Color.white.opacity(0.25))

                        Button {
                            state.clearCanvas()
                        } label: {
                            HStack(spacing: 3) {
                                Image(systemName: "trash")
                                Text("清空画布")
                            }
                            .font(.system(size: 11, weight: .medium))
                            .foregroundColor(Color(red: 252/255, green: 165/255, blue: 165/255))
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 9)
                    .background(Color.black.opacity(0.35))
                }
            } else {
                EmptyDropWelcomeView(state: state)
            }

            if state.isDropTargeted {
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(BrandPalette.mintLight, style: StrokeStyle(lineWidth: 3, dash: [10, 6]))
                    .background(BrandPalette.celadon.opacity(0.22).cornerRadius(18))
                    .padding(20)
                    .overlay(
                        VStack(spacing: 8) {
                            Image(systemName: "arrow.down.doc.fill")
                                .font(.system(size: 38))
                                .foregroundColor(BrandPalette.mintLight)
                            Text("松开鼠标导入图片（纯本地处理）")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundColor(.white)
                        }
                    )
            }
        }
    }
}

private struct EmptyDropWelcomeView: View {
    @ObservedObject var state: AppState

    private let columns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    var body: some View {
        VStack(spacing: 22) {
            // 青瓷 Hero 卡片
            VStack(spacing: 14) {
                Text("证件外发前，加一层安心防护")
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(Color.white.opacity(0.2)))

                Text("防盗水印 · 局部打码 · EXIF 隐私一键剥离")
                    .font(.system(size: 24, weight: .bold))
                    .foregroundColor(.white)

                Text("直接拖拽图片到此窗口，或选择本地照片、粘贴截图。\n所有处理 100% 在本机完成，零网络权限、不留存原图。")
                    .font(.system(size: 13))
                    .foregroundColor(.white.opacity(0.88))
                    .multilineTextAlignment(.center)
                    .lineSpacing(4)

                HStack(spacing: 12) {
                    Button {
                        state.openFilePanel()
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "photo.on.rectangle.angled")
                            Text("选择本地图片")
                        }
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(BrandPalette.celadonDark)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 10).fill(Color.white))
                    }
                    .buttonStyle(.plain)

                    Button {
                        state.pasteFromClipboard()
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "doc.on.clipboard")
                            Text("粘贴剪贴板 (⌘V)")
                        }
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(RoundedRectangle(cornerRadius: 10).fill(Color.white.opacity(0.2)))
                    }
                    .buttonStyle(.plain)

                    Button {
                        state.loadDemoCard()
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "sparkles")
                            Text("演示证件照体验")
                        }
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(.white)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 10)
                        .background(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(Color.white.opacity(0.45), lineWidth: 1)
                        )
                    }
                    .buttonStyle(.plain)
                }
                .padding(.top, 4)

                if state.hasImage {
                    Button {
                        state.resumeEditing()
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: "arrow.uturn.right")
                            Text("继续编辑当前照片（\(state.sourceDisplayName)）")
                        }
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(BrandPalette.mintLight)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(Capsule().fill(Color.black.opacity(0.22)))
                    }
                    .buttonStyle(.plain)
                    .padding(.top, 2)
                }
            }
            .padding(.horizontal, 34)
            .padding(.vertical, 30)
            .frame(maxWidth: 620)
            .background(
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .fill(
                        LinearGradient(
                            colors: [BrandPalette.celadon, Color(red: 13/255, green: 148/255, blue: 136/255), BrandPalette.celadonDark],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
            )
            .overlay(
                RoundedRectangle(cornerRadius: 22, style: .continuous)
                    .stroke(Color.white.opacity(0.16), lineWidth: 1)
            )

            // 3×3 高频预设
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text("高频防盗场景预设")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundColor(.white.opacity(0.85))
                    Spacer()
                    Button("管理模板") {
                        state.showManageTemplatesSheet = true
                    }
                    .buttonStyle(.plain)
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(BrandPalette.mintLight)
                }
                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(state.templates.prefix(9)) { tpl in
                        let selected = state.watermarkConfig.text == tpl.text
                        Button {
                            state.applyTemplate(tpl)
                        } label: {
                            HStack(spacing: 6) {
                                Circle()
                                    .fill(Color(nsColor: NSColor(cgColor: WatermarkColorOption(name: "", argb: tpl.colorArgb).cgColor) ?? .systemRed))
                                    .frame(width: 7, height: 7)
                                Text(tpl.title)
                                    .font(.system(size: 12, weight: .medium))
                                    .foregroundColor(.white)
                                    .lineLimit(1)
                                Spacer()
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(
                                RoundedRectangle(cornerRadius: 10)
                                    .fill(selected ? BrandPalette.celadon.opacity(0.65) : Color.white.opacity(0.08))
                            )
                            .overlay(
                                RoundedRectangle(cornerRadius: 10)
                                    .stroke(selected ? BrandPalette.mintLight : Color.white.opacity(0.12), lineWidth: 1)
                            )
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .frame(maxWidth: 620)
        }
        .padding(28)
    }
}

/// 基于 NSView + CoreGraphics 的实时 60fps 画布，与导出共用同一 WatermarkRenderer 入口。
private final class WatermarkCanvasNSView: NSView {
    var cgImage: CGImage? { didSet { needsDisplay = true } }
    var config: WatermarkConfig = WatermarkConfig() { didSet { needsDisplay = true } }
    var dateText: String = "" { didSet { needsDisplay = true } }
    var isRedactMode: Bool = false {
        didSet {
            window?.invalidateCursorRects(for: self)
            needsDisplay = true
        }
    }
    var activeRedactionMode: RedactionMode = .mosaic
    var brushSizeRatio: CGFloat = 0.045
    var zoom: CGFloat = 1.0 { didSet { needsDisplay = true } }
    var onCommitStroke: ((RedactionStroke) -> Void)?

    private var activePoints: [NormalizedPoint] = []

    override var isFlipped: Bool { true }

    override func resetCursorRects() {
        if isRedactMode {
            addCursorRect(bounds, cursor: .crosshair)
        } else {
            addCursorRect(bounds, cursor: .arrow)
        }
    }

    private func computeDrawRect() -> ImageViewportRect {
        guard let img = cgImage else {
            return ImageViewportRect(left: 0, top: 0, width: 0, height: 0)
        }
        let base = CoordinateMapper.computeFitRect(
            viewportWidth: bounds.width,
            viewportHeight: bounds.height,
            imageWidth: img.width,
            imageHeight: img.height
        )
        let scaledW = base.width * zoom
        let scaledH = base.height * zoom
        let left = (bounds.width - scaledW) / 2.0
        let top = (bounds.height - scaledH) / 2.0
        return ImageViewportRect(left: left, top: top, width: scaledW, height: scaledH)
    }

    override func draw(_ dirtyRect: NSRect) {
        guard let ctx = NSGraphicsContext.current?.cgContext, let img = cgImage else { return }
        let rect = computeDrawRect()
        guard rect.width > 0, rect.height > 0 else { return }

        // 投影卡片背景
        ctx.saveGState()
        ctx.setShadow(offset: CGSize(width: 0, height: -4), blur: 18, color: NSColor.black.withAlphaComponent(0.45).cgColor)
        ctx.setFillColor(NSColor.white.cgColor)
        ctx.fill(rect.cgRect)
        ctx.restoreGState()

        // 切换为原点左下角的局部坐标系绘制图像与水印
        ctx.saveGState()
        ctx.translateBy(x: rect.left, y: rect.top + rect.height)
        ctx.scaleBy(x: 1, y: -1)
        let localRect = CGRect(x: 0, y: 0, width: rect.width, height: rect.height)
        ctx.clip(to: localRect)
        ctx.interpolationQuality = .high
        ctx.draw(img, in: localRect)
        WatermarkRenderer.drawWatermark(in: ctx, width: rect.width, height: rect.height, config: config, dateText: dateText)
        ctx.restoreGState()

        // 当前正在涂抹的实时轨迹高亮
        if !activePoints.isEmpty {
            let strokeW = max(10.0, brushSizeRatio * min(rect.width, rect.height))
            let color: NSColor
            switch activeRedactionMode {
            case .mosaic: color = NSColor(srgbRed: 94/255, green: 234/255, blue: 212/255, alpha: 0.65)
            case .blur: color = NSColor(srgbRed: 147/255, green: 197/255, blue: 253/255, alpha: 0.65)
            case .solidBlack: color = NSColor(srgbRed: 17/255, green: 24/255, blue: 39/255, alpha: 0.85)
            }
            ctx.saveGState()
            if activePoints.count == 1 {
                let pt = CoordinateMapper.normalizedToView(point: activePoints[0], rect: rect)
                ctx.setFillColor(color.cgColor)
                ctx.fillEllipse(in: CGRect(x: pt.x - strokeW / 2, y: pt.y - strokeW / 2, width: strokeW, height: strokeW))
            } else {
                ctx.setStrokeColor(color.cgColor)
                ctx.setLineWidth(strokeW)
                ctx.setLineCap(.round)
                ctx.setLineJoin(.round)
                let first = CoordinateMapper.normalizedToView(point: activePoints[0], rect: rect)
                ctx.move(to: first)
                for i in 1..<activePoints.count {
                    ctx.addLine(to: CoordinateMapper.normalizedToView(point: activePoints[i], rect: rect))
                }
                ctx.strokePath()
            }
            ctx.restoreGState()
        }
    }

    override func mouseDown(with event: NSEvent) {
        guard isRedactMode else { return }
        let local = convert(event.locationInWindow, from: nil)
        let rect = computeDrawRect()
        guard rect.width > 0, rect.height > 0, rect.contains(x: local.x, y: local.y) else { return }
        let pt = NormalizedPoint(
            x: max(0, min(1, (local.x - rect.left) / rect.width)),
            y: max(0, min(1, (local.y - rect.top) / rect.height))
        )
        activePoints = [pt]
        needsDisplay = true
    }

    override func mouseDragged(with event: NSEvent) {
        guard isRedactMode, !activePoints.isEmpty else { return }
        let local = convert(event.locationInWindow, from: nil)
        let rect = computeDrawRect()
        guard rect.width > 0, rect.height > 0 else { return }
        let pt = NormalizedPoint(
            x: max(0, min(1, (local.x - rect.left) / rect.width)),
            y: max(0, min(1, (local.y - rect.top) / rect.height))
        )
        activePoints.append(pt)
        needsDisplay = true
    }

    override func mouseUp(with event: NSEvent) {
        guard isRedactMode, !activePoints.isEmpty else { return }
        let stroke = RedactionStroke(
            points: activePoints,
            mode: activeRedactionMode,
            brushSizeRatio: brushSizeRatio
        )
        activePoints.removeAll()
        needsDisplay = true
        onCommitStroke?(stroke)
    }
}

private struct NativeCanvasRepresentable: NSViewRepresentable {
    let cgImage: CGImage
    let config: WatermarkConfig
    let dateText: String
    let isRedactMode: Bool
    let activeRedactionMode: RedactionMode
    let brushSizeRatio: CGFloat
    let zoom: CGFloat
    let onCommitStroke: (RedactionStroke) -> Void

    func makeNSView(context: Context) -> WatermarkCanvasNSView {
        let view = WatermarkCanvasNSView()
        updateNSView(view, context: context)
        return view
    }

    func updateNSView(_ nsView: WatermarkCanvasNSView, context: Context) {
        nsView.cgImage = cgImage
        nsView.config = config
        nsView.dateText = dateText
        nsView.isRedactMode = isRedactMode
        nsView.activeRedactionMode = activeRedactionMode
        nsView.brushSizeRatio = brushSizeRatio
        nsView.zoom = zoom
        nsView.onCommitStroke = onCommitStroke
    }
}

private struct InspectorPanelView: View {
    @ObservedObject var state: AppState

    var body: some View {
        VStack(spacing: 0) {
            // 页签选择器
            Picker("", selection: $state.activeTab) {
                ForEach(InspectorTab.allCases) { tab in
                    let label = (tab == .privacy && state.exifReport.sensitiveCount > 0)
                        ? "\(tab.displayName)(\(state.exifReport.sensitiveCount))"
                        : tab.displayName
                    Text(label).tag(tab)
                }
            }
            .pickerStyle(.segmented)
            .padding(.horizontal, 14)
            .padding(.vertical, 12)

            Divider()

            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    switch state.activeTab {
                    case .watermark:
                        WatermarkInspectorSection(state: state)
                    case .redact:
                        RedactionInspectorSection(state: state)
                    case .privacy:
                        PrivacyInspectorSection(state: state)
                    }
                }
                .padding(16)
            }
        }
        .background(Color(NSColor.controlBackgroundColor))
    }
}

private struct WatermarkInspectorSection: View {
    @ObservedObject var state: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text("水印文案（支持换行）")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(.secondary)
                    Spacer()
                    if !state.watermarkConfig.text.isEmpty {
                        Button("清空") {
                            state.watermarkConfig.text = ""
                            state.scheduleConfigSave()
                        }
                        .buttonStyle(.plain)
                        .font(.system(size: 11))
                        .foregroundColor(.secondary)
                    }
                }
                TextEditor(text: Binding(
                    get: { state.watermarkConfig.text },
                    set: { newValue in
                        state.watermarkConfig.text = newValue
                        state.scheduleConfigSave()
                    }
                ))
                .font(.system(size: 13))
                .frame(height: 68)
                .padding(4)
                .background(RoundedRectangle(cornerRadius: 8).fill(Color(NSColor.textBackgroundColor)))
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color.secondary.opacity(0.28), lineWidth: 1))
            }

            // 常用模板横滑 + 新建
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text("场景模板")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundColor(.secondary)
                    Spacer()
                    Button("+ 存为模板") {
                        state.showAddTemplateSheet = true
                    }
                    .buttonStyle(.plain)
                    .font(.system(size: 11, weight: .medium))
                    .foregroundColor(BrandPalette.celadon)
                    Button("管理") {
                        state.showManageTemplatesSheet = true
                    }
                    .buttonStyle(.plain)
                    .font(.system(size: 11))
                    .foregroundColor(.secondary)
                }

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 6) {
                        ForEach(state.templates) { tpl in
                            let selected = state.watermarkConfig.text == tpl.text
                            Button {
                                state.applyTemplate(tpl)
                            } label: {
                                Text(tpl.title)
                                    .font(.system(size: 11, weight: .medium))
                                    .foregroundColor(selected ? .white : .primary)
                                    .padding(.horizontal, 10)
                                    .padding(.vertical, 5)
                                    .background(RoundedRectangle(cornerRadius: 7).fill(selected ? BrandPalette.celadon : Color.secondary.opacity(0.12)))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }

            // 排版模式
            VStack(alignment: .leading, spacing: 6) {
                Text("防裁切排版")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary)
                Picker("", selection: Binding(
                    get: { state.watermarkConfig.layout },
                    set: { state.watermarkConfig.layout = $0; state.scheduleConfigSave() }
                )) {
                    ForEach(WatermarkLayout.allCases) { layout in
                        Text(layout.shortName).tag(layout)
                    }
                }
                .pickerStyle(.segmented)
            }

            // 7 色色板
            VStack(alignment: .leading, spacing: 6) {
                Text("水印颜色")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary)
                HStack(spacing: 10) {
                    ForEach(WatermarkColorOption.all) { option in
                        let selected = state.watermarkConfig.colorArgb == option.argb
                        Button {
                            state.watermarkConfig.colorArgb = option.argb
                            state.scheduleConfigSave()
                        } label: {
                            Circle()
                                .fill(Color(nsColor: NSColor(cgColor: option.cgColor) ?? .gray))
                                .frame(width: 24, height: 24)
                                .overlay(
                                    Circle().stroke(selected ? BrandPalette.celadon : Color.secondary.opacity(0.35), lineWidth: selected ? 2.5 : 1)
                                )
                                .overlay(
                                    Image(systemName: "checkmark")
                                        .font(.system(size: 10, weight: .bold))
                                        .foregroundColor(option.argb == WatermarkColorOption.pureWhite.argb ? .black : .white)
                                        .opacity(selected ? 1 : 0)
                                )
                        }
                        .buttonStyle(.plain)
                        .help(option.name)
                    }
                }
            }

            // 开关
            Toggle("自动附带今日日期", isOn: Binding(
                get: { state.watermarkConfig.includeDate },
                set: { state.watermarkConfig.includeDate = $0; state.scheduleConfigSave() }
            ))
            Toggle("防融底反色描边", isOn: Binding(
                get: { state.watermarkConfig.enableContrastOutline },
                set: { state.watermarkConfig.enableContrastOutline = $0; state.scheduleConfigSave() }
            ))

            Divider()

            // 滑块参数
            InspectorSlider(label: "字号", valueText: "\(Int(round(state.watermarkConfig.fontSizeSp))) sp", value: Binding(
                get: { state.watermarkConfig.fontSizeSp },
                set: { state.watermarkConfig.fontSizeSp = $0; state.scheduleConfigSave() }
            ), range: 18...72)

            InspectorSlider(label: "不透明度", valueText: "\(Int(round(state.watermarkConfig.opacity * 100)))%", value: Binding(
                get: { state.watermarkConfig.opacity },
                set: { state.watermarkConfig.opacity = $0; state.scheduleConfigSave() }
            ), range: 0.12...0.95)

            InspectorSlider(label: "旋转角度", valueText: "\(Int(round(state.watermarkConfig.rotationDegrees)))°", value: Binding(
                get: { state.watermarkConfig.rotationDegrees },
                set: { state.watermarkConfig.rotationDegrees = $0; state.scheduleConfigSave() }
            ), range: -60...60)

            if state.watermarkConfig.layout == .tiledDiagonal {
                InspectorSlider(label: "平铺间距", valueText: String(format: "%.1fx", state.watermarkConfig.spacingFactor), value: Binding(
                    get: { state.watermarkConfig.spacingFactor },
                    set: { state.watermarkConfig.spacingFactor = $0; state.scheduleConfigSave() }
                ), range: 0.9...2.6)
            }
        }
    }
}

private struct RedactionInspectorSection: View {
    @ObservedObject var state: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("选择脱敏方式（导出时永久摧毁底层像素）")
                .font(.system(size: 12))
                .foregroundColor(.secondary)

            HStack(spacing: 8) {
                ForEach(RedactionMode.allCases) { mode in
                    let selected = state.activeRedactionMode == mode
                    let icon: String = {
                        switch mode {
                        case .mosaic: return "square.grid.3x3.fill"
                        case .blur: return "aqi.medium"
                        case .solidBlack: return "square.fill"
                        }
                    }()
                    Button {
                        state.activeRedactionMode = mode
                    } label: {
                        VStack(spacing: 6) {
                            Image(systemName: icon)
                                .font(.system(size: 18))
                            Text(mode.displayName)
                                .font(.system(size: 11, weight: selected ? .semibold : .regular))
                        }
                        .foregroundColor(selected ? BrandPalette.celadonDark : .primary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 12)
                        .background(
                            RoundedRectangle(cornerRadius: 10)
                                .fill(selected ? BrandPalette.privacyGreenSoft : Color.secondary.opacity(0.08))
                        )
                        .overlay(
                            RoundedRectangle(cornerRadius: 10)
                                .stroke(selected ? BrandPalette.celadon : Color.secondary.opacity(0.2), lineWidth: selected ? 1.5 : 1)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }

            InspectorSlider(
                label: "画笔粗细",
                valueText: "\(Int(round(state.brushSizeRatio * 100)))%",
                value: $state.brushSizeRatio,
                range: 0.02...0.11
            )

            HStack {
                Text("已涂抹 \(state.strokes.count) 笔")
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                Spacer()
                Button("撤销") { state.undo() }.disabled(!state.canUndo)
                Button("重做") { state.redo() }.disabled(!state.canRedo)
                Button("清空") { state.clearStrokes() }
                    .disabled(state.strokes.isEmpty)
                    .foregroundColor(state.strokes.isEmpty ? .secondary : .red)
            }
        }
    }
}

private struct PrivacyInspectorSection: View {
    @ObservedObject var state: AppState

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 6) {
                Toggle(isOn: $state.exportOptions.stripExif) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("导出时自动剥离 EXIF 隐私")
                            .font(.system(size: 12, weight: .semibold))
                        Text(state.exifReport.sensitiveCount > 0
                             ? "已检出 \(state.exifReport.sensitiveCount) 项隐藏元数据\(state.exifReport.isDemoSimulated ? "（演示模拟）" : "")"
                             : "当前照片未检出敏感 EXIF 标签")
                            .font(.system(size: 11))
                            .foregroundColor(.secondary)
                    }
                }
            }
            .padding(12)
            .background(RoundedRectangle(cornerRadius: 10).fill(BrandPalette.privacyGreenSoft.opacity(0.55)))

            if !state.exifReport.fields.isEmpty {
                VStack(spacing: 8) {
                    ForEach(state.exifReport.fields) { field in
                        HStack {
                            Text(field.label)
                                .font(.system(size: 11))
                                .foregroundColor(.secondary)
                            Spacer()
                            Text(field.value)
                                .font(.system(size: 11, weight: .medium))
                                .lineLimit(1)
                        }
                        if field.id != state.exifReport.fields.last?.id {
                            Divider()
                        }
                    }
                }
                .padding(12)
                .background(RoundedRectangle(cornerRadius: 10).fill(Color(NSColor.textBackgroundColor)))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(Color.secondary.opacity(0.2), lineWidth: 1))
            }

            VStack(alignment: .leading, spacing: 6) {
                Text("导出格式")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary)
                Picker("", selection: $state.exportOptions.format) {
                    ForEach(ExportFormat.allCases) { fmt in
                        Text(fmt.displayName).tag(fmt)
                    }
                }
                .pickerStyle(.segmented)
            }

            if state.exportOptions.format == .jpeg {
                InspectorSlider(
                    label: "JPEG 画质",
                    valueText: "\(Int(round(state.exportOptions.quality * 100)))%",
                    value: $state.exportOptions.quality,
                    range: 0.70...1.0
                )
            }

            Divider()

            VStack(spacing: 8) {
                Button {
                    state.copyExportToClipboard()
                } label: {
                    Label("复制无 EXIF 成图到剪贴板 (⇧⌘C)", systemImage: "doc.on.doc")
                        .frame(maxWidth: .infinity)
                }
                .disabled(!state.hasImage)

                Button {
                    state.exportToFile()
                } label: {
                    Label("导出纯净图片文件 (⌘S)", systemImage: "square.and.arrow.down")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .tint(BrandPalette.celadon)
                .disabled(!state.hasImage)

                Button {
                    state.refreshPrivacyAudit()
                    state.showPrivacySheet = true
                } label: {
                    Label("查看本机零网络权限自检", systemImage: "wifi.slash")
                        .frame(maxWidth: .infinity)
                }
            }
        }
    }
}

private struct InspectorSlider: View {
    let label: String
    let valueText: String
    @Binding var value: Double
    let range: ClosedRange<Double>

    var body: some View {
        VStack(spacing: 4) {
            HStack {
                Text(label)
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                Spacer()
                Text(valueText)
                    .font(.system(size: 12, weight: .semibold, design: .monospaced))
                    .foregroundColor(BrandPalette.celadon)
            }
            Slider(value: $value, in: range)
                .tint(BrandPalette.celadon)
        }
    }
}

private struct MacPrivacyAuditSheet: View {
    let audit: MacPrivacyAuditResult?
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                Image(systemName: "checkmark.shield.fill")
                    .font(.system(size: 26))
                    .foregroundColor(BrandPalette.privacyGreen)
                VStack(alignment: .leading) {
                    Text("macOS 隐私与架构自检")
                        .font(.system(size: 17, weight: .bold))
                    Text("纯原生 SwiftUI + CoreGraphics + ImageIO，无 WebView / 无网络代码")
                        .font(.system(size: 11))
                        .foregroundColor(.secondary)
                }
            }

            if let audit {
                auditRow("运行架构", detail: audit.architecture)
                auditRow("网络访问框架 / Entitlement", detail: audit.hasNetworkFramework ? "检测到" : "未引入（0 网络能力）")
                auditRow("原图留存策略", detail: audit.storesOriginalImages ? "会保存" : "仅内存处理，关闭即释放")
                auditRow("系统依赖框架", detail: audit.linkedLibraries.joined(separator: ", "))
            }

            HStack {
                Spacer()
                Button("完成") { dismiss() }
                    .buttonStyle(.borderedProminent)
                    .tint(BrandPalette.celadon)
            }
            .padding(.top, 6)
        }
        .padding(22)
        .frame(width: 440)
    }

    private func auditRow(_ title: String, detail: String) -> some View {
        HStack(alignment: .top) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundColor(BrandPalette.privacyGreen)
            Text(title)
                .font(.system(size: 12, weight: .semibold))
            Spacer()
            Text(detail)
                .font(.system(size: 11))
                .foregroundColor(.secondary)
                .multilineTextAlignment(.trailing)
        }
        .padding(10)
        .background(RoundedRectangle(cornerRadius: 8).fill(BrandPalette.privacyGreenSoft.opacity(0.45)))
    }
}

private struct AddTemplateSheet: View {
    @ObservedObject var state: AppState
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("保存为常用模板")
                .font(.system(size: 16, weight: .bold))
            TextField("模板名称（例如：车管所过户）", text: $state.newTemplateTitle)
                .textFieldStyle(.roundedBorder)
            Text("当前文案：\n\(state.watermarkConfig.text)")
                .font(.system(size: 12))
                .foregroundColor(.secondary)
                .lineLimit(4)
            HStack {
                Spacer()
                Button("取消") {
                    state.newTemplateTitle = ""
                    dismiss()
                }
                Button("保存") {
                    let title = state.newTemplateTitle
                    state.newTemplateTitle = ""
                    state.saveCurrentAsTemplate(title: title)
                }
                .buttonStyle(.borderedProminent)
                .tint(BrandPalette.celadon)
                .disabled(state.newTemplateTitle.trimmingCharacters(in: .whitespaces).isEmpty)
            }
        }
        .padding(20)
        .frame(width: 360)
    }
}

private struct ManageTemplatesSheet: View {
    @ObservedObject var state: AppState
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("水印模板管理")
                .font(.system(size: 16, weight: .bold))
            List {
                ForEach(state.templates) { tpl in
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            HStack(spacing: 6) {
                                Text(tpl.title).font(.system(size: 13, weight: .semibold))
                                if tpl.isCustom {
                                    Text("自定义")
                                        .font(.system(size: 10, weight: .medium))
                                        .foregroundColor(BrandPalette.celadon)
                                }
                            }
                            Text(tpl.text.replacingOccurrences(of: "\n", with: " · "))
                                .font(.system(size: 11))
                                .foregroundColor(.secondary)
                                .lineLimit(1)
                        }
                        Spacer()
                        Button("选用") {
                            state.applyTemplate(tpl)
                            dismiss()
                        }
                        if tpl.isCustom {
                            Button("删除") {
                                state.deleteCustomTemplate(id: tpl.id)
                            }
                            .foregroundColor(.red)
                        }
                    }
                    .padding(.vertical, 3)
                }
            }
            .frame(height: 300)

            HStack {
                Spacer()
                Button("新增当前为模板") {
                    dismiss()
                    state.showAddTemplateSheet = true
                }
                Button("关闭") { dismiss() }
                    .buttonStyle(.borderedProminent)
                    .tint(BrandPalette.celadon)
            }
        }
        .padding(20)
        .frame(width: 460)
    }
}
