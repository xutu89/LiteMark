import AppKit
import CoreGraphics
import CoreText
import Foundation

public enum WatermarkRenderer {
    private static let referenceSide: CGFloat = 1080.0

    /// 在标准 CoreGraphics 上下文中（原点左下角、Y 轴向上）绘制防盗水印，预览与导出共用同一入口。
    public static func drawWatermark(
        in context: CGContext,
        width: CGFloat,
        height: CGFloat,
        config: WatermarkConfig,
        dateText: String
    ) {
        guard width > 0, height > 0 else { return }
        let resolved = config.resolvedText(dateText: dateText)
        let lines = resolved
            .split(separator: "\n")
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
        guard !lines.isEmpty else { return }

        let scale = min(width, height) / referenceSide
        let opacity = CGFloat(max(0.05, min(1.0, config.opacity)))
        let fontSize = max(10.0, CGFloat(max(14.0, min(96.0, config.fontSizeSp))) * scale)

        let baseR = CGFloat((config.colorArgb >> 16) & 0xFF) / 255.0
        let baseG = CGFloat((config.colorArgb >> 8) & 0xFF) / 255.0
        let baseB = CGFloat(config.colorArgb & 0xFF) / 255.0
        let fillColor = NSColor(srgbRed: baseR, green: baseG, blue: baseB, alpha: opacity)

        let light = isLightColor(argb: config.colorArgb)
        let outlineAlpha = min(0.86, opacity * 0.72)
        let outlineColor = light
            ? NSColor(srgbRed: 15.0 / 255.0, green: 23.0 / 255.0, blue: 42.0 / 255.0, alpha: outlineAlpha)
            : NSColor(srgbRed: 1.0, green: 1.0, blue: 1.0, alpha: outlineAlpha)

        context.saveGState()
        context.clip(to: CGRect(x: 0, y: 0, width: width, height: height))

        switch config.layout {
        case .tiledDiagonal:
            drawTiledDiagonal(
                in: context, width: width, height: height, lines: lines,
                config: config, fontSize: fontSize, fillColor: fillColor, outlineColor: outlineColor
            )
        case .centerStamp:
            drawCenterStamp(
                in: context, width: width, height: height, lines: lines,
                config: config, scale: scale, fontSize: fontSize,
                fillColor: fillColor, outlineColor: outlineColor
            )
        case .antiCropGrid:
            drawAntiCropGrid(
                in: context, width: width, height: height, lines: lines,
                config: config, fontSize: fontSize, fillColor: fillColor, outlineColor: outlineColor
            )
        }

        context.restoreGState()
    }

    public static func renderWatermark(
        on source: CGImage,
        config: WatermarkConfig,
        dateText: String
    ) -> CGImage? {
        let width = source.width
        let height = source.height
        let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()
        guard let ctx = CGContext(
            data: nil,
            width: width,
            height: height,
            bitsPerComponent: 8,
            bytesPerRow: width * 4,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else {
            return nil
        }
        ctx.draw(source, in: CGRect(x: 0, y: 0, width: width, height: height))
        drawWatermark(in: ctx, width: CGFloat(width), height: CGFloat(height), config: config, dateText: dateText)
        return ctx.makeImage()
    }

    private static func makeFont(size: CGFloat) -> NSFont {
        NSFont.systemFont(ofSize: size, weight: .bold)
    }

    private static func drawTiledDiagonal(
        in ctx: CGContext,
        width: CGFloat,
        height: CGFloat,
        lines: [String],
        config: WatermarkConfig,
        fontSize: CGFloat,
        fillColor: NSColor,
        outlineColor: NSColor
    ) {
        let font = makeFont(size: fontSize)
        let metrics = measureBlock(lines: lines, font: font, lineMultiplier: 1.32)
        let spacing = CGFloat(max(0.8, min(2.8, config.spacingFactor)))

        let stepX = max(metrics.maxWidth * 1.25 * (0.65 + spacing * 0.35), fontSize * 3.8)
        let stepY = max(metrics.totalHeight * 1.75 * (0.6 + spacing * 0.4), fontSize * 3.2)

        let diagonal = hypot(width, height)
        let halfSpan = diagonal * 0.78
        // Android rotate(degrees) 为顺时针正角；CoreGraphics rotate 为逆时针正角，故取反保持与 Android 版完全一致
        let radians = -CGFloat(config.rotationDegrees) * .pi / 180.0

        ctx.saveGState()
        ctx.translateBy(x: width / 2.0, y: height / 2.0)
        ctx.rotate(by: radians)

        var rowIndex = 0
        var y = -halfSpan
        while y <= halfSpan {
            let stagger = (rowIndex % 2 == 1) ? stepX * 0.5 : 0.0
            var x = -halfSpan - stepX + stagger
            while x <= halfSpan + stepX {
                drawTextBlock(
                    in: ctx, lines: lines, font: font, centerX: x, centerY: y,
                    lineHeight: metrics.lineHeight, fillColor: fillColor,
                    outlineColor: config.enableContrastOutline ? outlineColor : nil
                )
                x += stepX
            }
            y += stepY
            rowIndex += 1
        }

        ctx.restoreGState()
    }

    private static func drawCenterStamp(
        in ctx: CGContext,
        width: CGFloat,
        height: CGFloat,
        lines: [String],
        config: WatermarkConfig,
        scale: CGFloat,
        fontSize: CGFloat,
        fillColor: NSColor,
        outlineColor: NSColor
    ) {
        let stampSize = min(fontSize * 1.55, min(width, height) * 0.14)
        let font = makeFont(size: stampSize)
        let metrics = measureBlock(lines: lines, font: font, lineMultiplier: 1.32)
        let padX = stampSize * 1.08
        let padY = stampSize * 0.70

        let rect = CGRect(
            x: -metrics.maxWidth / 2.0 - padX,
            y: -metrics.totalHeight / 2.0 - padY,
            width: metrics.maxWidth + padX * 2.0,
            height: metrics.totalHeight + padY * 2.0
        )
        let radius = max(6.0, 18.0 * scale)
        let outerWidth = max(3.0, 7.0 * scale)
        let innerWidth = max(1.2, 2.6 * scale)
        let radians = -CGFloat(config.rotationDegrees) * .pi / 180.0

        ctx.saveGState()
        ctx.translateBy(x: width / 2.0, y: height / 2.0)
        ctx.rotate(by: radians)

        let outerPath = CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil)
        if config.enableContrastOutline {
            ctx.saveGState()
            ctx.setStrokeColor(outlineColor.cgColor)
            ctx.setLineWidth(outerWidth + 4.0 * scale)
            ctx.addPath(outerPath)
            ctx.strokePath()
            ctx.restoreGState()
        }

        ctx.setStrokeColor(fillColor.cgColor)
        ctx.setLineWidth(outerWidth)
        ctx.addPath(outerPath)
        ctx.strokePath()

        let inset = max(4.0, 10.0 * scale)
        let innerRect = rect.insetBy(dx: inset, dy: inset)
        let innerRadius = radius * 0.7
        let innerPath = CGPath(roundedRect: innerRect, cornerWidth: innerRadius, cornerHeight: innerRadius, transform: nil)
        ctx.setLineWidth(innerWidth)
        ctx.addPath(innerPath)
        ctx.strokePath()

        drawTextBlock(
            in: ctx, lines: lines, font: font, centerX: 0, centerY: 0,
            lineHeight: metrics.lineHeight, fillColor: fillColor,
            outlineColor: config.enableContrastOutline ? outlineColor : nil
        )
        ctx.restoreGState()
    }

    private static func drawAntiCropGrid(
        in ctx: CGContext,
        width: CGFloat,
        height: CGFloat,
        lines: [String],
        config: WatermarkConfig,
        fontSize: CGFloat,
        fillColor: NSColor,
        outlineColor: NSColor
    ) {
        let baseSize = min(fontSize * 1.12, min(width, height) * 0.10)
        let radians = -CGFloat(config.rotationDegrees) * .pi / 180.0
        // 归一化锚点 (原点左下角)
        let anchors: [(CGFloat, CGFloat, Bool)] = [
            (0.22, 0.78, false),
            (0.78, 0.78, false),
            (0.50, 0.50, true),
            (0.22, 0.22, false),
            (0.78, 0.22, false)
        ]

        for (ax, ay, isCenter) in anchors {
            let size = isCenter ? baseSize * 1.18 : baseSize
            let font = makeFont(size: size)
            let lineHeight = size * 1.30
            ctx.saveGState()
            ctx.translateBy(x: width * ax, y: height * ay)
            ctx.rotate(by: radians)
            drawTextBlock(
                in: ctx, lines: lines, font: font, centerX: 0, centerY: 0,
                lineHeight: lineHeight, fillColor: fillColor,
                outlineColor: config.enableContrastOutline ? outlineColor : nil
            )
            ctx.restoreGState()
        }
    }

    private static func measureBlock(lines: [String], font: NSFont, lineMultiplier: CGFloat) -> (maxWidth: CGFloat, lineHeight: CGFloat, totalHeight: CGFloat) {
        let lineHeight = font.pointSize * lineMultiplier
        let attrs: [NSAttributedString.Key: Any] = [.font: font]
        var maxWidth: CGFloat = font.pointSize * 2.0
        for line in lines {
            let ctLine = CTLineCreateWithAttributedString(NSAttributedString(string: line, attributes: attrs))
            let w = CGFloat(CTLineGetTypographicBounds(ctLine, nil, nil, nil))
            if w > maxWidth { maxWidth = w }
        }
        return (maxWidth, lineHeight, CGFloat(lines.count) * lineHeight)
    }

    private static func drawTextBlock(
        in ctx: CGContext,
        lines: [String],
        font: NSFont,
        centerX: CGFloat,
        centerY: CGFloat,
        lineHeight: CGFloat,
        fillColor: NSColor,
        outlineColor: NSColor?
    ) {
        let ascent = CTFontGetAscent(font)
        let descent = CTFontGetDescent(font)
        let baselineOffset = -(ascent - descent) / 2.0
        // 由上到下排布行，CoreGraphics Y 向上
        let topBaseline = centerY + (CGFloat(lines.count - 1) * lineHeight) / 2.0 + baselineOffset

        for (index, line) in lines.enumerated() {
            let y = topBaseline - CGFloat(index) * lineHeight

            if let outline = outlineColor {
                let strokeAttrs: [NSAttributedString.Key: Any] = [
                    .font: font,
                    .strokeColor: outline,
                    .strokeWidth: 14.0
                ]
                let ctStroke = CTLineCreateWithAttributedString(NSAttributedString(string: line, attributes: strokeAttrs))
                let w = CGFloat(CTLineGetTypographicBounds(ctStroke, nil, nil, nil))
                ctx.textPosition = CGPoint(x: centerX - w / 2.0, y: y)
                CTLineDraw(ctStroke, ctx)
            }

            let fillAttrs: [NSAttributedString.Key: Any] = [
                .font: font,
                .foregroundColor: fillColor
            ]
            let ctFill = CTLineCreateWithAttributedString(NSAttributedString(string: line, attributes: fillAttrs))
            let w = CGFloat(CTLineGetTypographicBounds(ctFill, nil, nil, nil))
            ctx.textPosition = CGPoint(x: centerX - w / 2.0, y: y)
            CTLineDraw(ctFill, ctx)
        }
    }

    private static func isLightColor(argb: UInt32) -> Bool {
        let r = Double((argb >> 16) & 0xFF)
        let g = Double((argb >> 8) & 0xFF)
        let b = Double(argb & 0xFF)
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0 > 0.62
    }
}
