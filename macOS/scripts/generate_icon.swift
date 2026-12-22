import AppKit
import CoreGraphics
import Foundation

guard CommandLine.arguments.count > 1 else {
    fputs("Usage: generate_icon <output_1024.png>\n", stderr)
    exit(1)
}
let outURL = URL(fileURLWithPath: CommandLine.arguments[1])
let size = 1024
let colorSpace = CGColorSpace(name: CGColorSpace.sRGB)!
let ctx = CGContext(
    data: nil,
    width: size,
    height: size,
    bitsPerComponent: 8,
    bytesPerRow: size * 4,
    space: colorSpace,
    bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
)!

// macOS 标准圆角矩形留白 (100px inset -> 824x824)
let iconRect = CGRect(x: 100, y: 100, width: 824, height: 824)
let squircle = CGPath(roundedRect: iconRect, cornerWidth: 185, cornerHeight: 185, transform: nil)

// 外阴影
ctx.saveGState()
ctx.setShadow(offset: CGSize(width: 0, height: -18), blur: 32, color: CGColor(srgbRed: 0, green: 0, blue: 0, alpha: 0.28))
ctx.setFillColor(CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1))
ctx.addPath(squircle)
ctx.fillPath()
ctx.restoreGState()

// 主背景渐变
ctx.saveGState()
ctx.addPath(squircle)
ctx.clip()
let gradColors = [
    CGColor(srgbRed: 0.051, green: 0.580, blue: 0.533, alpha: 1),
    CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1),
    CGColor(srgbRed: 0.067, green: 0.369, blue: 0.349, alpha: 1)
] as CFArray
let grad = CGGradient(colorsSpace: colorSpace, colors: gradColors, locations: [0, 0.5, 1])!
ctx.drawLinearGradient(grad, start: CGPoint(x: 100, y: 924), end: CGPoint(x: 924, y: 100), options: [])

// 斜向防盗暗纹
ctx.setFillColor(CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 0.08))
for offset in stride(from: -600, through: 1200, by: 220) {
    ctx.beginPath()
    ctx.move(to: CGPoint(x: offset, y: 0))
    ctx.addLine(to: CGPoint(x: offset + 80, y: 0))
    ctx.addLine(to: CGPoint(x: offset + 1104, y: 1024))
    ctx.addLine(to: CGPoint(x: offset + 1024, y: 1024))
    ctx.closePath()
    ctx.fillPath()
}
ctx.restoreGState()

// 白色圆角证件卡片
let cardRect = CGRect(x: 230, y: 310, width: 564, height: 404)
let cardPath = CGPath(roundedRect: cardRect, cornerWidth: 52, cornerHeight: 52, transform: nil)
ctx.saveGState()
ctx.setShadow(offset: CGSize(width: 0, height: -10), blur: 24, color: CGColor(srgbRed: 0, green: 0, blue: 0, alpha: 0.18))
ctx.setFillColor(CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 0.98))
ctx.addPath(cardPath)
ctx.fillPath()
ctx.restoreGState()

// 证件信息条
ctx.setFillColor(CGColor(srgbRed: 0.80, green: 0.984, blue: 0.945, alpha: 1))
ctx.addPath(CGPath(roundedRect: CGRect(x: 290, y: 590, width: 230, height: 42), cornerWidth: 12, cornerHeight: 12, transform: nil))
ctx.fillPath()

ctx.setFillColor(CGColor(srgbRed: 0.60, green: 0.965, blue: 0.894, alpha: 1))
ctx.addPath(CGPath(roundedRect: CGRect(x: 290, y: 518, width: 170, height: 34), cornerWidth: 10, cornerHeight: 10, transform: nil))
ctx.fillPath()

ctx.setFillColor(CGColor(srgbRed: 0.886, green: 0.910, blue: 0.941, alpha: 1))
ctx.addPath(CGPath(roundedRect: CGRect(x: 290, y: 382, width: 310, height: 34), cornerWidth: 10, cornerHeight: 10, transform: nil))
ctx.fillPath()

// 右侧头像框
let avatarRect = CGRect(x: 616, y: 454, width: 124, height: 178)
ctx.setFillColor(CGColor(srgbRed: 0.886, green: 0.910, blue: 0.941, alpha: 1))
ctx.addPath(CGPath(roundedRect: avatarRect, cornerWidth: 22, cornerHeight: 22, transform: nil))
ctx.fillPath()

// 斜向青瓷防盗印章
ctx.saveGState()
ctx.translateBy(x: 512, y: 512)
ctx.rotate(by: 0.36)
let stampOuter = CGRect(x: -245, y: -76, width: 490, height: 152)
let stampOuterPath = CGPath(roundedRect: stampOuter, cornerWidth: 24, cornerHeight: 24, transform: nil)
ctx.setFillColor(CGColor(srgbRed: 1, green: 1, blue: 1, alpha: 0.86))
ctx.addPath(stampOuterPath)
ctx.fillPath()
ctx.setStrokeColor(CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1))
ctx.setLineWidth(18)
ctx.addPath(stampOuterPath)
ctx.strokePath()

let stampInner = stampOuter.insetBy(dx: 22, dy: 22)
ctx.setLineWidth(6)
ctx.addPath(CGPath(roundedRect: stampInner, cornerWidth: 14, cornerHeight: 14, transform: nil))
ctx.strokePath()

ctx.setFillColor(CGColor(srgbRed: 0.059, green: 0.463, blue: 0.431, alpha: 1))
ctx.addPath(CGPath(roundedRect: CGRect(x: -175, y: -22, width: 350, height: 44), cornerWidth: 10, cornerHeight: 10, transform: nil))
ctx.fillPath()
ctx.restoreGState()

let cgImg = ctx.makeImage()!
let rep = NSBitmapImageRep(cgImage: cgImg)
let png = rep.representation(using: .png, properties: [:])!
try png.write(to: outURL)
print("Generated icon: \(outURL.path) (\(png.count) bytes)")
