import CoreGraphics
import Foundation
import ImageIO

public enum ExifPrivacyManager {
    public static let maxDimension: Int = 2400

    public static func scanExif(data: Data) -> ExifScanReport {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let props = CGImageSourceCopyPropertiesAtIndex(source, 0, nil) as? [CFString: Any] else {
            return .empty
        }

        var fields: [ExifFieldInfo] = []
        var hasGps = false

        if let gps = props[kCGImagePropertyGPSDictionary] as? [CFString: Any] {
            let lat = gps[kCGImagePropertyGPSLatitude] as? Double
            let lon = gps[kCGImagePropertyGPSLongitude] as? Double
            let latRef = (gps[kCGImagePropertyGPSLatitudeRef] as? String) ?? "N"
            let lonRef = (gps[kCGImagePropertyGPSLongitudeRef] as? String) ?? "E"
            if let lat, let lon {
                hasGps = true
                let signedLat = latRef.uppercased() == "S" ? -lat : lat
                let signedLon = lonRef.uppercased() == "W" ? -lon : lon
                fields.append(
                    ExifFieldInfo(
                        tag: "GPSLatitude",
                        label: "GPS 拍摄定位",
                        value: String(format: "%.4f, %.4f", signedLat, signedLon)
                    )
                )
            }
        }

        if let tiff = props[kCGImagePropertyTIFFDictionary] as? [CFString: Any] {
            if let make = (tiff[kCGImagePropertyTIFFMake] as? String)?.trimmingCharacters(in: .whitespaces), !make.isEmpty {
                fields.append(ExifFieldInfo(tag: "Make", label: "设备品牌", value: make))
            }
            if let model = (tiff[kCGImagePropertyTIFFModel] as? String)?.trimmingCharacters(in: .whitespaces), !model.isEmpty {
                fields.append(ExifFieldInfo(tag: "Model", label: "设备型号", value: model))
            }
            if let sw = (tiff[kCGImagePropertyTIFFSoftware] as? String)?.trimmingCharacters(in: .whitespaces), !sw.isEmpty {
                fields.append(ExifFieldInfo(tag: "Software", label: "处理软件", value: sw))
            }
            if let artist = (tiff[kCGImagePropertyTIFFArtist] as? String)?.trimmingCharacters(in: .whitespaces), !artist.isEmpty {
                fields.append(ExifFieldInfo(tag: "Artist", label: "作者信息", value: artist))
            }
            if let copy = (tiff[kCGImagePropertyTIFFCopyright] as? String)?.trimmingCharacters(in: .whitespaces), !copy.isEmpty {
                fields.append(ExifFieldInfo(tag: "Copyright", label: "版权信息", value: copy))
            }
        }

        if let exif = props[kCGImagePropertyExifDictionary] as? [CFString: Any] {
            if let dt = (exif[kCGImagePropertyExifDateTimeOriginal] as? String)?.trimmingCharacters(in: .whitespaces), !dt.isEmpty {
                fields.append(ExifFieldInfo(tag: "DateTimeOriginal", label: "拍摄时间", value: dt))
            }
            if let uid = (exif[kCGImagePropertyExifImageUniqueID] as? String)?.trimmingCharacters(in: .whitespaces), !uid.isEmpty {
                fields.append(ExifFieldInfo(tag: "ImageUniqueID", label: "图像唯一 ID", value: uid))
            }
            if let body = (exif[kCGImagePropertyExifBodySerialNumber] as? String)?.trimmingCharacters(in: .whitespaces), !body.isEmpty {
                fields.append(ExifFieldInfo(tag: "BodySerialNumber", label: "机身序列号", value: body))
            }
        }

        let orientationRaw = (props[kCGImagePropertyOrientation] as? UInt32)
            ?? (props[kCGImagePropertyOrientation] as? NSNumber)?.uint32Value
            ?? 1

        return ExifScanReport(
            fields: fields,
            orientationRaw: orientationRaw,
            hasGps: hasGps,
            isDemoSimulated: false
        )
    }

    /// 限制长边防止大图 OOM，并依据 EXIF 方向将像素扶正（剥离元数据前必做）。
    public static func loadOrientedImage(
        from data: Data,
        maxDimension: Int = maxDimension
    ) -> (CGImage, ExifScanReport)? {
        let report = scanExif(data: data)
        guard let source = CGImageSourceCreateWithData(data as CFData, nil) else {
            return nil
        }
        let thumbOptions: [CFString: Any] = [
            kCGImageSourceCreateThumbnailFromImageAlways: true,
            kCGImageSourceShouldCacheImmediately: true,
            kCGImageSourceCreateThumbnailWithTransform: true,
            kCGImageSourceThumbnailMaxPixelSize: maxDimension
        ]
        if let upright = CGImageSourceCreateThumbnailAtIndex(source, 0, thumbOptions as CFDictionary) {
            return (upright, report)
        }
        guard let fallback = CGImageSourceCreateImageAtIndex(source, 0, nil) else {
            return nil
        }
        return (fallback, report)
    }

    /// 通过 ImageIO 重新编码输出纯净 JPEG/PNG，绝不写入任何 EXIF / GPS / TIFF 元数据。
    public static func encodeStrippedImage(
        cgImage: CGImage,
        options: ExportOptions
    ) -> Data? {
        let output = NSMutableData()
        guard let destination = CGImageDestinationCreateWithData(
            output as CFMutableData,
            options.format.uti as CFString,
            1,
            nil
        ) else {
            return nil
        }

        var props: [CFString: Any] = [
            kCGImagePropertyOrientation: 1
        ]
        if options.format == .jpeg {
            props[kCGImageDestinationLossyCompressionQuality] = max(0.6, min(1.0, options.quality))
        }

        CGImageDestinationAddImage(destination, cgImage, props as CFDictionary)
        guard CGImageDestinationFinalize(destination) else {
            return nil
        }
        return output as Data
    }
}
