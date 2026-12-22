import AppKit
import CoreGraphics
import Foundation
import ImageIO

var passed = 0
var failed = 0

func check(_ condition: Bool, _ name: String) {
    if condition {
        passed += 1
        print("  [PASS] \(name)")
    } else {
        failed += 1
        print("  [FAIL] \(name)")
    }
}

func sampleBytes(from image: CGImage) -> [UInt8] {
    let w = image.width, h = image.height
    var buf = [UInt8](repeating: 0, count: w * h * 4)
    let cs = CGColorSpace(name: CGColorSpace.sRGB)!
    let ctx = CGContext(data: &buf, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w * 4, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
    ctx.draw(image, in: CGRect(x: 0, y: 0, width: w, height: h))
    return buf
}

func diffCount(_ a: [UInt8], _ b: [UInt8], w: Int, x0: Int, y0: Int, x1: Int, y1: Int) -> Int {
    var d = 0
    for y in y0..<y1 {
        for x in x0..<x1 {
            let i = (y * w + x) * 4
            if a[i] != b[i] || a[i+1] != b[i+1] || a[i+2] != b[i+2] { d += 1 }
        }
    }
    return d
}

print("=== LiteMark macOS Native Core Tests ===")

// 1. CoordinateMapper tests
let fitLand = CoordinateMapper.computeFitRect(viewportWidth: 1000, viewportHeight: 1000, imageWidth: 2000, imageHeight: 1000)
check(abs(fitLand.top - 250) < 0.01 && abs(fitLand.height - 500) < 0.01, "CoordinateMapper landscape fit rect")
let fitPort = CoordinateMapper.computeFitRect(viewportWidth: 1000, viewportHeight: 1000, imageWidth: 1000, imageHeight: 2000)
check(abs(fitPort.left - 250) < 0.01 && abs(fitPort.width - 500) < 0.01, "CoordinateMapper portrait fit rect")
check(CoordinateMapper.viewToNormalized(viewX: 500, viewY: 100, viewportWidth: 1000, viewportHeight: 1000, imageWidth: 2000, imageHeight: 1000) == nil, "CoordinateMapper outside click returns nil")
let centerPt = CoordinateMapper.viewToNormalized(viewX: 500, viewY: 500, viewportWidth: 1000, viewportHeight: 1000, imageWidth: 2000, imageHeight: 1000)
check(centerPt != nil && abs(centerPt!.x - 0.5) < 0.001 && abs(centerPt!.y - 0.5) < 0.001, "CoordinateMapper center click maps to (0.5, 0.5)")
let clamped = CoordinateMapper.viewToNormalizedClamped(viewX: -120, viewY: 1400, viewportWidth: 1000, viewportHeight: 1000, imageWidth: 2000, imageHeight: 1000)
check(clamped.x == 0 && clamped.y == 1, "CoordinateMapper drag clamping")

// 2. WatermarkRenderer tests (all 3 layouts + blank + date)
let demo = DemoCardGenerator.generateDemoIdCard()
let demoBytes = sampleBytes(from: demo)
for layout in WatermarkLayout.allCases {
    let cfg = WatermarkConfig(text: "仅供租房签约使用\n他用无效", layout: layout, opacity: 0.55)
    let out = WatermarkRenderer.renderWatermark(on: demo, config: cfg, dateText: "2026-12-24")
    check(out != nil, "WatermarkRenderer renders \(layout.rawValue)")
    if let out {
        let d = diffCount(demoBytes, sampleBytes(from: out), w: demo.width, x0: 0, y0: 0, x1: demo.width, y1: demo.height)
        check(d > 5000, "WatermarkRenderer \(layout.rawValue) modifies >5000 pixels (got \(d))")
    }
}
let blankOut = WatermarkRenderer.renderWatermark(on: demo, config: WatermarkConfig(text: "   "), dateText: "2026-12-24")!
check(diffCount(demoBytes, sampleBytes(from: blankOut), w: demo.width, x0: 0, y0: 0, x1: demo.width, y1: demo.height) == 0, "WatermarkRenderer blank text is safe no-op")
check(WatermarkConfig(text: "DEMO", includeDate: true).resolvedText(dateText: "2026-12-24") == "DEMO\n2026-12-24", "WatermarkConfig includes date")

// 3. RedactionRenderer tests (checkerboard mosaic/blur/solid + single tap)
let cw = 400, ch = 400
let cs = CGColorSpace(name: CGColorSpace.sRGB)!
let cbCtx = CGContext(data: nil, width: cw, height: ch, bitsPerComponent: 8, bytesPerRow: cw * 4, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
cbCtx.setFillColor(CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 1))
cbCtx.fill(CGRect(x: 0, y: 0, width: cw, height: ch))
cbCtx.setFillColor(CGColor(srgbRed: 0, green: 0, blue: 0, alpha: 1))
for y in stride(from: 0, to: ch, by: 8) {
    for x in stride(from: 0, to: cw, by: 8) {
        if ((x / 8) + (y / 8)) % 2 == 0 {
            cbCtx.fill(CGRect(x: x, y: y, width: 8, height: 8))
        }
    }
}
let checkerboard = cbCtx.makeImage()!
let cbBytes = sampleBytes(from: checkerboard)
for mode in RedactionMode.allCases {
    let stroke = RedactionStroke(points: [NormalizedPoint(x: 0.25, y: 0.5), NormalizedPoint(x: 0.75, y: 0.5)], mode: mode, brushSizeRatio: 0.12)
    let out = RedactionRenderer.applyRedactions(to: checkerboard, strokes: [stroke])!
    let ob = sampleBytes(from: out)
    let insideDiff = diffCount(cbBytes, ob, w: cw, x0: 140, y0: 180, x1: 260, y1: 220)
    let cornerDiff = diffCount(cbBytes, ob, w: cw, x0: 0, y0: 0, x1: 50, y1: 50)
    check(insideDiff > 200, "RedactionRenderer \(mode.rawValue) alters stroke region (got \(insideDiff))")
    check(cornerDiff == 0, "RedactionRenderer \(mode.rawValue) preserves far corner")
}
let tapOut = RedactionRenderer.applyRedactions(to: checkerboard, strokes: [RedactionStroke(points: [NormalizedPoint(x: 0.5, y: 0.5)], mode: .solidBlack, brushSizeRatio: 0.1)])!
check(diffCount(cbBytes, sampleBytes(from: tapOut), w: cw, x0: 190, y0: 190, x1: 210, y1: 210) > 50, "RedactionRenderer single tap draws circular mask")

// 4. ExifPrivacyManager test: inject GPS + Make + Model + DateTime + Orientation(90°/6) -> scan -> orient -> strip -> rescan 0
let rawOut = NSMutableData()
let dest = CGImageDestinationCreateWithData(rawOut as CFMutableData, "public.jpeg" as CFString, 1, nil)!
let injectedProps: [CFString: Any] = [
    kCGImagePropertyOrientation: 6, // Rotate 90 CW
    kCGImagePropertyTIFFDictionary: [
        kCGImagePropertyTIFFMake: "TestApple",
        kCGImagePropertyTIFFModel: "iPhone 16 Pro",
        kCGImagePropertyTIFFSoftware: "Camera 18"
    ],
    kCGImagePropertyExifDictionary: [
        kCGImagePropertyExifDateTimeOriginal: "2026:12:24 14:40:00"
    ],
    kCGImagePropertyGPSDictionary: [
        kCGImagePropertyGPSLatitude: 31.2304,
        kCGImagePropertyGPSLatitudeRef: "N",
        kCGImagePropertyGPSLongitude: 121.4737,
        kCGImagePropertyGPSLongitudeRef: "E"
    ]
]
CGImageDestinationAddImage(dest, demo, injectedProps as CFDictionary)
check(CGImageDestinationFinalize(dest), "ExifPrivacyManager test JPEG created")

let before = ExifPrivacyManager.scanExif(data: rawOut as Data)
check(before.hasGps && before.sensitiveCount >= 5 && before.orientationRaw == 6, "ExifPrivacyManager scans GPS/Make/Model/Software/DateTime/Orientation (found \(before.sensitiveCount))")

let (oriented, _) = ExifPrivacyManager.loadOrientedImage(from: rawOut as Data)!
check(oriented.width == 760 && oriented.height == 1200, "ExifPrivacyManager rotates 1200x760 -> 760x1200 before stripping")

let stripped = ExifPrivacyManager.encodeStrippedImage(cgImage: oriented, options: ExportOptions(format: .jpeg, quality: 0.92, stripExif: true))!
let after = ExifPrivacyManager.scanExif(data: stripped)
check(!after.hasGps && after.sensitiveCount == 0, "ExifPrivacyManager strips ALL sensitive EXIF & GPS (after count=\(after.sensitiveCount))")

// 5. TemplateRepository persistence test
let suiteName = "com.litemark.mac.test.\(UUID().uuidString)"
let tempDefaults = UserDefaults(suiteName: suiteName)!
let repo = TemplateRepository(defaults: tempDefaults)
let customTpl = WatermarkTemplate(id: "c1", title: "车管所", text: "仅供车管所过户", layout: .centerStamp, colorArgb: WatermarkColorOption.celadon.argb)
repo.addCustomTemplate(customTpl)
check(repo.loadCustomTemplates().count == 1 && repo.loadAllTemplates().count == TemplateRepository.builtInTemplates.count + 1, "TemplateRepository adds custom template")
repo.deleteCustomTemplate(id: "c1")
check(repo.loadCustomTemplates().isEmpty, "TemplateRepository deletes custom template")
let testCfg = WatermarkConfig(text: "TEST", layout: .antiCropGrid, fontSizeSp: 42, opacity: 0.6, rotationDegrees: -12, spacingFactor: 1.7, colorArgb: WatermarkColorOption.celadon.argb, includeDate: false, enableContrastOutline: true)
repo.saveLastConfig(testCfg)
check(repo.loadLastConfig() == testCfg, "TemplateRepository round-trips config")
tempDefaults.removePersistentDomain(forName: suiteName)

// 6. Generate real macOS rendered samples for visual inspection
let sampleDir = URL(fileURLWithPath: CommandLine.arguments.count > 1 ? CommandLine.arguments[1] : "../docs/samples")
try? FileManager.default.createDirectory(at: sampleDir, withIntermediateDirectories: true)
let sampleStrokes = [
    RedactionStroke(points: [NormalizedPoint(x: 0.35, y: 0.84), NormalizedPoint(x: 0.62, y: 0.84)], mode: .mosaic, brushSizeRatio: 0.085),
    RedactionStroke(points: [NormalizedPoint(x: 0.81, y: 0.35), NormalizedPoint(x: 0.81, y: 0.45)], mode: .blur, brushSizeRatio: 0.14)
]
let tiled = RedactionRenderer.composeFinalImage(source: demo, strokes: sampleStrokes, config: WatermarkConfig(text: "仅供租房签约实名使用\n再次复印或他用无效", layout: .tiledDiagonal, opacity: 0.45, includeDate: true), dateText: "2026-12-24")!
let stamp = RedactionRenderer.composeFinalImage(source: demo, strokes: sampleStrokes, config: WatermarkConfig(text: "仅供银行开户核验使用\n再次复印或他用无效", layout: .centerStamp, opacity: 0.65, rotationDegrees: -18, colorArgb: WatermarkColorOption.celadon.argb, includeDate: true), dateText: "2026-12-24")!
try ExifPrivacyManager.encodeStrippedImage(cgImage: tiled, options: ExportOptions(format: .png, quality: 1.0))!.write(to: sampleDir.appendingPathComponent("mac_sample_tiled.png"))
try ExifPrivacyManager.encodeStrippedImage(cgImage: stamp, options: ExportOptions(format: .png, quality: 1.0))!.write(to: sampleDir.appendingPathComponent("mac_sample_stamp.png"))
print("Saved macOS sample renders to \(sampleDir.path)")

print("=== SUMMARY: \(passed) passed, \(failed) failed ===")
if failed > 0 { exit(1) }
