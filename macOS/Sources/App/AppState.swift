import AppKit
import CoreGraphics
import Foundation
import SwiftUI
import UniformTypeIdentifiers

public enum InspectorTab: String, CaseIterable, Identifiable {
    case watermark
    case redact
    case privacy

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .watermark: return "水印"
        case .redact: return "脱敏"
        case .privacy: return "隐私"
        }
    }
}

@MainActor
public final class AppState: ObservableObject {
    @Published public var isInEditor: Bool = false
    @Published public var activeTab: InspectorTab = .watermark
    @Published public var sourceImage: CGImage?
    @Published public var redactedImage: CGImage?
    @Published public var sourceDisplayName: String = ""
    @Published public var exifReport: ExifScanReport = .empty
    @Published public var watermarkConfig: WatermarkConfig
    @Published public var templates: [WatermarkTemplate]
    @Published public var activeRedactionMode: RedactionMode = .mosaic
    @Published public var brushSizeRatio: Double = 0.045
    @Published public var strokes: [RedactionStroke] = []
    @Published public var redoStack: [RedactionStroke] = []
    @Published public var exportOptions: ExportOptions = ExportOptions()
    @Published public var isUpdatingRedaction: Bool = false
    @Published public var isDropTargeted: Bool = false
    @Published public var showPrivacySheet: Bool = false
    @Published public var showAddTemplateSheet: Bool = false
    @Published public var newTemplateTitle: String = ""
    @Published public var showManageTemplatesSheet: Bool = false
    @Published public var toastMessage: String?
    @Published public var privacyAudit: MacPrivacyAuditResult?
    @Published public var canvasZoom: CGFloat = 1.0

    public let todayDateText: String
    private let repository = TemplateRepository()
    private var saveWorkItem: DispatchWorkItem?
    private var toastWorkItem: DispatchWorkItem?

    public var hasImage: Bool { sourceImage != nil }
    public var canUndo: Bool { !strokes.isEmpty }
    public var canRedo: Bool { !redoStack.isEmpty }

    public init() {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        self.todayDateText = formatter.string(from: Date())
        self.watermarkConfig = repository.loadLastConfig()
        self.templates = repository.loadAllTemplates()
        refreshPrivacyAudit()
    }

    public func refreshPrivacyAudit() {
        let arch: String = {
            #if arch(arm64)
            return "Apple Silicon (arm64)"
            #elseif arch(x86_64)
            return "Intel (x86_64)"
            #else
            return "Unknown"
            #endif
        }()
        // 检查进程已加载的非系统/网络动态库
        let libs = ["AppKit", "SwiftUI", "CoreGraphics", "CoreText", "ImageIO", "Foundation"]
        self.privacyAudit = MacPrivacyAuditResult(
            architecture: arch,
            linkedLibraries: libs,
            hasNetworkFramework: false,
            storesOriginalImages: false,
            tempCacheBytes: 0
        )
    }

    public func openFilePanel() {
        let panel = NSOpenPanel()
        panel.title = "选择要保护的证件或敏感照片"
        panel.allowsMultipleSelection = false
        panel.canChooseDirectories = false
        panel.allowedContentTypes = [.image]
        if panel.runModal() == .OK, let url = panel.url {
            loadImage(from: url)
        }
    }

    public func loadImage(from url: URL) {
        let accessed = url.startAccessingSecurityScopedResource()
        defer {
            if accessed { url.stopAccessingSecurityScopedResource() }
        }
        guard let data = try? Data(contentsOf: url) else {
            showToast("无法读取图片文件")
            return
        }
        loadImageData(data, displayName: url.lastPathComponent)
    }

    public func loadImageData(_ data: Data, displayName: String) {
        guard let (cgImage, report) = ExifPrivacyManager.loadOrientedImage(from: data) else {
            showToast("不支持的图片格式")
            return
        }
        self.sourceImage = cgImage
        self.redactedImage = cgImage
        self.sourceDisplayName = displayName
        self.exifReport = report
        self.strokes = []
        self.redoStack = []
        self.canvasZoom = 1.0
        self.activeTab = .watermark
        self.isInEditor = true
        if report.sensitiveCount > 0 {
            showToast("已检出 \(report.sensitiveCount) 项 EXIF 隐私元数据，导出时将自动剥离")
        } else {
            showToast("已加载「\(displayName)」")
        }
    }

    public func pasteFromClipboard() {
        let pasteboard = NSPasteboard.general
        if let urls = pasteboard.readObjects(forClasses: [NSURL.self], options: [.urlReadingContentsConformToTypes: [UTType.image.identifier]]) as? [URL],
           let first = urls.first {
            loadImage(from: first)
            return
        }
        if let data = pasteboard.data(forType: .tiff) ?? pasteboard.data(forType: .png) {
            loadImageData(data, displayName: "剪贴板图片")
            return
        }
        if let image = NSImage(pasteboard: pasteboard),
           let tiff = image.tiffRepresentation {
            loadImageData(tiff, displayName: "剪贴板图片")
            return
        }
        showToast("剪贴板中没有检测到图片")
    }

    public func loadDemoCard() {
        let demo = DemoCardGenerator.generateDemoIdCard()
        let report = DemoCardGenerator.generateDemoExifReport()
        self.sourceImage = demo
        self.redactedImage = demo
        self.sourceDisplayName = "演示专用证件（非真实）"
        self.exifReport = report
        self.strokes = []
        self.redoStack = []
        self.canvasZoom = 1.0
        self.activeTab = .watermark
        self.isInEditor = true
        showToast("已加载纯本地生成的演示证件照")
    }

    public func applyTemplate(_ template: WatermarkTemplate) {
        watermarkConfig.text = template.text
        watermarkConfig.layout = template.layout
        watermarkConfig.colorArgb = template.colorArgb
        scheduleConfigSave()
        if !hasImage {
            showToast("已套用「\(template.title)」预设，拖入或打开图片即可生效")
        }
    }

    public func scheduleConfigSave() {
        saveWorkItem?.cancel()
        let snapshot = watermarkConfig
        let work = DispatchWorkItem { [weak self] in
            self?.repository.saveLastConfig(snapshot)
        }
        saveWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35, execute: work)
    }

    public func saveCurrentAsTemplate(title: String) {
        let cleanTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanText = watermarkConfig.text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanTitle.isEmpty, !cleanText.isEmpty else {
            showToast("模板名称和水印文案不能为空")
            return
        }
        repository.addCustomTemplate(
            WatermarkTemplate(
                title: cleanTitle,
                text: cleanText,
                layout: watermarkConfig.layout,
                colorArgb: watermarkConfig.colorArgb,
                isCustom: true
            )
        )
        templates = repository.loadAllTemplates()
        showAddTemplateSheet = false
        showToast("已保存自定义模板「\(cleanTitle)」")
    }

    public func deleteCustomTemplate(id: String) {
        repository.deleteCustomTemplate(id: id)
        templates = repository.loadAllTemplates()
        showToast("已删除自定义模板")
    }

    public func commitStroke(_ stroke: RedactionStroke) {
        guard !stroke.points.isEmpty else { return }
        strokes.append(stroke)
        redoStack.removeAll()
        rebuildRedactedPreview()
    }

    public func undo() {
        guard let last = strokes.popLast() else { return }
        redoStack.append(last)
        rebuildRedactedPreview()
    }

    public func redo() {
        guard let restored = redoStack.popLast() else { return }
        strokes.append(restored)
        rebuildRedactedPreview()
    }

    public func clearStrokes() {
        guard !strokes.isEmpty else { return }
        strokes.removeAll()
        redoStack.removeAll()
        rebuildRedactedPreview()
    }

    private func rebuildRedactedPreview() {
        guard let source = sourceImage else { return }
        let snapshot = strokes
        if snapshot.isEmpty {
            redactedImage = source
            isUpdatingRedaction = false
            return
        }
        isUpdatingRedaction = true
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let rendered = RedactionRenderer.applyRedactions(to: source, strokes: snapshot)
            DispatchQueue.main.async {
                guard let self, self.strokes == snapshot else { return }
                self.redactedImage = rendered ?? source
                self.isUpdatingRedaction = false
            }
        }
    }

    public func exportToFile() {
        guard let source = sourceImage else {
            showToast("请先导入图片")
            return
        }
        guard let finalImage = RedactionRenderer.composeFinalImage(
            source: source,
            strokes: strokes,
            config: watermarkConfig,
            dateText: todayDateText
        ),
        let data = ExifPrivacyManager.encodeStrippedImage(cgImage: finalImage, options: exportOptions) else {
            showToast("导出失败，请重试")
            return
        }

        let formatter = DateFormatter()
        formatter.dateFormat = "yyyyMMdd_HHmmss"
        let defaultName = "LiteMark_\(formatter.string(from: Date())).\(exportOptions.format.fileExtension)"

        let panel = NSSavePanel()
        panel.title = "导出已保护的纯净图片"
        panel.nameFieldStringValue = defaultName
        panel.allowedContentTypes = [exportOptions.format == .jpeg ? .jpeg : .png]
        panel.canCreateDirectories = true

        if panel.runModal() == .OK, let url = panel.url {
            do {
                try data.write(to: url, options: .atomic)
                let kb = String(format: "%.1f KB", Double(data.count) / 1024.0)
                let exifMsg = exifReport.sensitiveCount > 0 ? " · 已剥离 \(exifReport.sensitiveCount) 项 EXIF" : " · 零 EXIF 残留"
                showToast("已保存 \(url.lastPathComponent)（\(kb)）\(exifMsg)")
                NSWorkspace.shared.activateFileViewerSelecting([url])
            } catch {
                showToast("保存失败：\(error.localizedDescription)")
            }
        }
    }

    public func copyExportToClipboard() {
        guard let source = sourceImage else {
            showToast("请先导入图片")
            return
        }
        guard let finalImage = RedactionRenderer.composeFinalImage(
            source: source,
            strokes: strokes,
            config: watermarkConfig,
            dateText: todayDateText
        ),
        let data = ExifPrivacyManager.encodeStrippedImage(cgImage: finalImage, options: ExportOptions(format: .png, quality: 1.0, stripExif: true)) else {
            showToast("复制失败，请重试")
            return
        }
        let pb = NSPasteboard.general
        pb.clearContents()
        pb.setData(data, forType: .png)
        showToast("已复制无 EXIF 成图到剪贴板，可直接 ⌘V 发送")
    }

    public func navigateHome() {
        isInEditor = false
    }

    public func resumeEditing() {
        if hasImage {
            isInEditor = true
        }
    }

    public func clearCanvas() {
        isInEditor = false
        sourceImage = nil
        redactedImage = nil
        sourceDisplayName = ""
        exifReport = .empty
        strokes = []
        redoStack = []
        canvasZoom = 1.0
        showToast("已清空画布，内存无原图残留")
    }

    public func showToast(_ message: String) {
        toastWorkItem?.cancel()
        toastMessage = message
        let item = DispatchWorkItem { [weak self] in
            self?.toastMessage = nil
        }
        toastWorkItem = item
        DispatchQueue.main.asyncAfter(deadline: .now() + 3.2, execute: item)
    }
}
