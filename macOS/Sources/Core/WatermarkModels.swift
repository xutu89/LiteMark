import CoreGraphics
import Foundation

public enum WatermarkLayout: String, CaseIterable, Codable, Identifiable {
    case tiledDiagonal
    case centerStamp
    case antiCropGrid

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .tiledDiagonal: return "全图斜向平铺"
        case .centerStamp: return "居中防盗印章"
        case .antiCropGrid: return "五点防裁切矩阵"
        }
    }

    public var shortName: String {
        switch self {
        case .tiledDiagonal: return "平铺"
        case .centerStamp: return "印章"
        case .antiCropGrid: return "五点"
        }
    }
}

public struct WatermarkColorOption: Identifiable, Equatable {
    public let name: String
    public let argb: UInt32
    public var id: UInt32 { argb }

    public var cgColor: CGColor {
        let r = CGFloat((argb >> 16) & 0xFF) / 255.0
        let g = CGFloat((argb >> 8) & 0xFF) / 255.0
        let b = CGFloat(argb & 0xFF) / 255.0
        let a = CGFloat((argb >> 24) & 0xFF) / 255.0
        return CGColor(srgbRed: r, green: g, blue: b, alpha: a)
    }

    public static let deepSlate = WatermarkColorOption(name: "深灰墨", argb: 0xFF1E293B)
    public static let pureWhite = WatermarkColorOption(name: "纯白", argb: 0xFFFFFFFF)
    public static let alertRed = WatermarkColorOption(name: "警示红", argb: 0xFFDC2626)
    public static let celadon = WatermarkColorOption(name: "青瓷绿", argb: 0xFF0F766E)
    public static let amber = WatermarkColorOption(name: "琥珀橙", argb: 0xFFD97706)
    public static let inkBlack = WatermarkColorOption(name: "深墨黑", argb: 0xFF0F172A)
    public static let coolGray = WatermarkColorOption(name: "淡蓝灰", argb: 0xFF64748B)

    public static let all: [WatermarkColorOption] = [
        deepSlate, pureWhite, alertRed, celadon, amber, inkBlack, coolGray
    ]
}

public struct WatermarkConfig: Codable, Equatable {
    public var text: String
    public var layout: WatermarkLayout
    public var fontSizeSp: Double
    public var opacity: Double
    public var rotationDegrees: Double
    public var spacingFactor: Double
    public var colorArgb: UInt32
    public var includeDate: Bool
    public var enableContrastOutline: Bool

    public init(
        text: String = "仅供租房签约实名使用\n再次复印或他用无效",
        layout: WatermarkLayout = .tiledDiagonal,
        fontSizeSp: Double = 38.0,
        opacity: Double = 0.42,
        rotationDegrees: Double = -28.0,
        spacingFactor: Double = 1.4,
        colorArgb: UInt32 = WatermarkColorOption.alertRed.argb,
        includeDate: Bool = true,
        enableContrastOutline: Bool = true
    ) {
        self.text = text
        self.layout = layout
        self.fontSizeSp = fontSizeSp
        self.opacity = opacity
        self.rotationDegrees = rotationDegrees
        self.spacingFactor = spacingFactor
        self.colorArgb = colorArgb
        self.includeDate = includeDate
        self.enableContrastOutline = enableContrastOutline
    }

    public func resolvedText(dateText: String) -> String {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }
        let cleanDate = dateText.trimmingCharacters(in: .whitespacesAndNewlines)
        if includeDate && !cleanDate.isEmpty {
            return "\(trimmed)\n\(cleanDate)"
        }
        return trimmed
    }
}

public struct WatermarkTemplate: Codable, Identifiable, Equatable {
    public let id: String
    public let title: String
    public let text: String
    public let layout: WatermarkLayout
    public let colorArgb: UInt32
    public let isCustom: Bool

    public init(
        id: String = UUID().uuidString,
        title: String,
        text: String,
        layout: WatermarkLayout = .tiledDiagonal,
        colorArgb: UInt32 = WatermarkColorOption.alertRed.argb,
        isCustom: Bool = false
    ) {
        self.id = id
        self.title = title
        self.text = text
        self.layout = layout
        self.colorArgb = colorArgb
        self.isCustom = isCustom
    }
}

public enum RedactionMode: String, CaseIterable, Identifiable, Sendable {
    case mosaic
    case blur
    case solidBlack

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .mosaic: return "马赛克"
        case .blur: return "柔焦模糊"
        case .solidBlack: return "纯黑遮挡"
        }
    }
}

public struct NormalizedPoint: Equatable, Sendable {
    public let x: CGFloat
    public let y: CGFloat

    public init(x: CGFloat, y: CGFloat) {
        self.x = x
        self.y = y
    }
}

public struct RedactionStroke: Identifiable, Equatable, Sendable {
    public let id = UUID()
    public let points: [NormalizedPoint]
    public let mode: RedactionMode
    public let brushSizeRatio: CGFloat

    public init(
        points: [NormalizedPoint],
        mode: RedactionMode = .mosaic,
        brushSizeRatio: CGFloat = 0.045
    ) {
        self.points = points
        self.mode = mode
        self.brushSizeRatio = brushSizeRatio
    }
}

public struct ExifFieldInfo: Identifiable, Equatable {
    public var id: String { tag }
    public let tag: String
    public let label: String
    public let value: String
    public let isSensitive: Bool

    public init(tag: String, label: String, value: String, isSensitive: Bool = true) {
        self.tag = tag
        self.label = label
        self.value = value
        self.isSensitive = isSensitive
    }
}

public struct ExifScanReport: Equatable {
    public let fields: [ExifFieldInfo]
    public let orientationRaw: UInt32
    public let hasGps: Bool
    public let isDemoSimulated: Bool

    public var sensitiveCount: Int {
        fields.filter { $0.isSensitive }.count
    }

    public init(
        fields: [ExifFieldInfo] = [],
        orientationRaw: UInt32 = 1,
        hasGps: Bool = false,
        isDemoSimulated: Bool = false
    ) {
        self.fields = fields
        self.orientationRaw = orientationRaw
        self.hasGps = hasGps
        self.isDemoSimulated = isDemoSimulated
    }

    public static let empty = ExifScanReport()
}

public enum ExportFormat: String, CaseIterable, Identifiable {
    case jpeg
    case png

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .jpeg: return "JPEG"
        case .png: return "PNG"
        }
    }

    public var fileExtension: String {
        switch self {
        case .jpeg: return "jpg"
        case .png: return "png"
        }
    }

    public var uti: String {
        switch self {
        case .jpeg: return "public.jpeg"
        case .png: return "public.png"
        }
    }
}

public struct ExportOptions: Equatable {
    public var format: ExportFormat
    public var quality: Double
    public var stripExif: Bool

    public init(format: ExportFormat = .jpeg, quality: Double = 0.92, stripExif: Bool = true) {
        self.format = format
        self.quality = quality
        self.stripExif = stripExif
    }
}

public struct MacPrivacyAuditResult: Equatable {
    public let architecture: String
    public let linkedLibraries: [String]
    public let hasNetworkFramework: Bool
    public let storesOriginalImages: Bool
    public let tempCacheBytes: Int64

    public var isZeroNetworkVerified: Bool { !hasNetworkFramework }
}
