import AppKit
import CoreGraphics
import CoreText
import Foundation

public enum DemoCardGenerator {
    public static func generateDemoIdCard() -> CGImage {
        let width = 1200
        let height = 760
        let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()
        let ctx = CGContext(
            data: nil,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: width * 4,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        )!

        let fullRect = CGRect(x: 0, y: 0, width: width, height: height)
        let cardPath = CGPath(roundedRect: fullRect, cornerWidth: 42, cornerHeight: 42, transform: nil)
        ctx.saveGState()
        ctx.addPath(cardPath)
        ctx.clip()

        // 渐变底纹
        let colors = [
            CGColor(srgbRed: 0.90, green: 0.96, blue: 0.945, alpha: 1),
            CGColor(srgbRed: 0.973, green: 0.980, blue: 0.988, alpha: 1),
            CGColor(srgbRed: 0.933, green: 0.949, blue: 1.0, alpha: 1)
        ] as CFArray
        if let gradient = CGGradient(colorsSpace: colorSpace, colors: colors, locations: [0, 0.55, 1]) {
            ctx.drawLinearGradient(gradient, start: CGPoint(x: 0, y: height), end: CGPoint(x: width, y: 0), options: [])
        }

        // 防伪斜纹
        ctx.setStrokeColor(CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 0.05))
        ctx.setLineWidth(2)
        var sx = -height
        while sx < width + height {
            ctx.move(to: CGPoint(x: sx, y: 0))
            ctx.addLine(to: CGPoint(x: sx + height, y: height))
            sx += 44
        }
        ctx.strokePath()
        ctx.restoreGState()

        // 外框
        ctx.setStrokeColor(CGColor(srgbRed: 0.80, green: 0.84, blue: 0.88, alpha: 1))
        ctx.setLineWidth(4)
        ctx.addPath(CGPath(roundedRect: fullRect.insetBy(dx: 6, dy: 6), cornerWidth: 40, cornerHeight: 40, transform: nil))
        ctx.strokePath()

        // 演示标识角标 (CoreGraphics Y 向上，y = 760 - androidY)
        let badgeRect = CGRect(x: 72, y: 652, width: 296, height: 54)
        ctx.setFillColor(CGColor(srgbRed: 0.80, green: 0.984, blue: 0.945, alpha: 1))
        ctx.addPath(CGPath(roundedRect: badgeRect, cornerWidth: 14, cornerHeight: 14, transform: nil))
        ctx.fillPath()
        drawText("DEMO · 演示专用证件", x: 96, y: 670, size: 25, weight: .bold, color: NSColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1), in: ctx)

        let labelColor = NSColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1)
        let inkColor = NSColor(srgbRed: 0.059, green: 0.090, blue: 0.165, alpha: 1)
        let bodyColor = NSColor(srgbRed: 0.118, green: 0.161, blue: 0.231, alpha: 1)

        drawText("姓名", x: 76, y: 562, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("林示例", x: 178, y: 560, size: 36, weight: .bold, color: inkColor, in: ctx)

        drawText("性别", x: 76, y: 486, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("女", x: 178, y: 486, size: 31, weight: .regular, color: bodyColor, in: ctx)
        drawText("民族", x: 300, y: 486, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("汉", x: 402, y: 486, size: 31, weight: .regular, color: bodyColor, in: ctx)

        drawText("出生", x: 76, y: 410, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("1996 年 08 月 18 日", x: 178, y: 410, size: 31, weight: .regular, color: bodyColor, in: ctx)

        drawText("住址", x: 76, y: 326, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("某省某市示例区清风路 88 号", x: 178, y: 326, size: 31, weight: .regular, color: bodyColor, in: ctx)
        drawText("虚构花园 3 栋 602 室", x: 178, y: 276, size: 31, weight: .regular, color: bodyColor, in: ctx)

        // 证件号码底条
        let idRect = CGRect(x: 68, y: 82, width: 1064, height: 84)
        ctx.setFillColor(CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 0.07))
        ctx.addPath(CGPath(roundedRect: idRect, cornerWidth: 16, cornerHeight: 16, transform: nil))
        ctx.fillPath()
        drawText("证件号码", x: 88, y: 114, size: 28, weight: .bold, color: labelColor, in: ctx)
        drawText("110101199608180000", x: 256, y: 110, size: 40, weight: .bold, color: inkColor, mono: true, in: ctx)

        // 右侧头像框
        let avatarRect = CGRect(x: 828, y: 248, width: 282, height: 380)
        ctx.setFillColor(CGColor(srgbRed: 0.886, green: 0.910, blue: 0.941, alpha: 1))
        ctx.addPath(CGPath(roundedRect: avatarRect, cornerWidth: 20, cornerHeight: 20, transform: nil))
        ctx.fillPath()

        ctx.saveGState()
        ctx.addPath(CGPath(roundedRect: avatarRect, cornerWidth: 20, cornerHeight: 20, transform: nil))
        ctx.clip()
        ctx.setFillColor(CGColor(srgbRed: 0.580, green: 0.639, blue: 0.722, alpha: 1))
        ctx.fillEllipse(in: CGRect(x: 907, y: 432, width: 124, height: 124))
        ctx.fillEllipse(in: CGRect(x: 835, y: 128, width: 268, height: 268))
        ctx.restoreGState()

        drawText("示例头像区域", x: 903, y: 270, size: 22, weight: .regular, color: NSColor(srgbRed: 0.392, green: 0.455, blue: 0.545, alpha: 1), in: ctx)
        drawText("本图由代码纯本地生成，仅用于轻水印功能体验，非真实证件", x: 76, y: 36, size: 22, weight: .regular, color: NSColor(srgbRed: 0.392, green: 0.455, blue: 0.545, alpha: 1), in: ctx)

        return ctx.makeImage()!
    }

    public static func generateDemoExifReport() -> ExifScanReport {
        ExifScanReport(
            fields: [
                ExifFieldInfo(tag: "GPSLatitude", label: "GPS 拍摄定位", value: "31.2304, 121.4737（模拟）"),
                ExifFieldInfo(tag: "Make", label: "设备品牌", value: "DemoMac（模拟）"),
                ExifFieldInfo(tag: "Model", label: "设备型号", value: "iPhone 16 Pro（模拟）"),
                ExifFieldInfo(tag: "DateTimeOriginal", label: "拍摄时间", value: "2026:12:24 14:40:00（模拟）"),
                ExifFieldInfo(tag: "Software", label: "处理软件", value: "System Camera（模拟）")
            ],
            orientationRaw: 1,
            hasGps: true,
            isDemoSimulated: true
        )
    }

    private static func drawText(
        _ string: String,
        x: CGFloat,
        y: CGFloat,
        size: CGFloat,
        weight: NSFont.Weight,
        color: NSColor,
        mono: Bool = false,
        in ctx: CGContext
    ) {
        let font = mono
            ? NSFont.monospacedSystemFont(ofSize: size, weight: weight)
            : NSFont.systemFont(ofSize: size, weight: weight)
        let attrs: [NSAttributedString.Key: Any] = [
            .font: font,
            .foregroundColor: color
        ]
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: string, attributes: attrs))
        ctx.textPosition = CGPoint(x: x, y: y)
        CTLineDraw(line, ctx)
    }
}
