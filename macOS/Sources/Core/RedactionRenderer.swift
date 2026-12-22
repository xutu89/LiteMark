import CoreGraphics
import Foundation

public enum RedactionRenderer {
    private static let solidMaskColor = CGColor(
        srgbRed: 17.0 / 255.0,
        green: 24.0 / 255.0,
        blue: 39.0 / 255.0,
        alpha: 1.0
    )

    public static func composeFinalImage(
        source: CGImage,
        strokes: [RedactionStroke],
        config: WatermarkConfig,
        dateText: String
    ) -> CGImage? {
        guard let redacted = applyRedactions(to: source, strokes: strokes) else {
            return nil
        }
        return WatermarkRenderer.renderWatermark(on: redacted, config: config, dateText: dateText)
    }

    public static func applyRedactions(
        to source: CGImage,
        strokes: [RedactionStroke]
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

        let fullRect = CGRect(x: 0, y: 0, width: width, height: height)
        ctx.draw(source, in: fullRect)
        if strokes.isEmpty {
            return ctx.makeImage()
        }

        let minSide = CGFloat(min(width, height))
        var cachedMosaic: CGImage?
        var cachedBlur: CGImage?

        for stroke in strokes where !stroke.points.isEmpty {
            let strokeWidth = max(8.0, min(0.25, max(0.01, stroke.brushSizeRatio)) * minSide)
            let path = buildStrokePath(stroke: stroke, width: width, height: height, strokeWidth: strokeWidth)

            ctx.saveGState()
            switch stroke.mode {
            case .solidBlack:
                ctx.setFillColor(solidMaskColor)
                ctx.addPath(path)
                ctx.fillPath()
            case .mosaic:
                if cachedMosaic == nil {
                    cachedMosaic = createMosaicImage(from: source)
                }
                if let mosaic = cachedMosaic {
                    ctx.addPath(path)
                    ctx.clip()
                    ctx.draw(mosaic, in: fullRect)
                }
            case .blur:
                if cachedBlur == nil {
                    cachedBlur = createBlurImage(from: source)
                }
                if let blurred = cachedBlur {
                    ctx.addPath(path)
                    ctx.clip()
                    ctx.draw(blurred, in: fullRect)
                }
            }
            ctx.restoreGState()
        }

        return ctx.makeImage()
    }

    private static func buildStrokePath(
        stroke: RedactionStroke,
        width: Int,
        height: Int,
        strokeWidth: CGFloat
    ) -> CGPath {
        if stroke.points.count == 1 {
            let center = CoordinateMapper.normalizedToCGImage(point: stroke.points[0], imageWidth: width, imageHeight: height)
            let r = strokeWidth / 2.0
            return CGPath(ellipseIn: CGRect(x: center.x - r, y: center.y - r, width: strokeWidth, height: strokeWidth), transform: nil)
        }
        let openPath = CGMutablePath()
        let first = CoordinateMapper.normalizedToCGImage(point: stroke.points[0], imageWidth: width, imageHeight: height)
        openPath.move(to: first)
        for i in 1..<stroke.points.count {
            let pt = CoordinateMapper.normalizedToCGImage(point: stroke.points[i], imageWidth: width, imageHeight: height)
            openPath.addLine(to: pt)
        }
        return openPath.copy(strokingWithWidth: strokeWidth, lineCap: .round, lineJoin: .round, miterLimit: 2.0)
    }

    /// 逐块均值（Box-Averaged）马赛克算法，确保细笔画不漏点、像素块均匀清晰。
    public static func createMosaicImage(from source: CGImage, blockDivisor: Int = 56) -> CGImage? {
        let w = max(1, source.width)
        let h = max(1, source.height)
        let blockSize = max(12, min(w, h) / blockDivisor)
        let bytesPerRow = w * 4
        var pixels = [UInt8](repeating: 0, count: h * bytesPerRow)
        let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()

        guard let ctx = CGContext(
            data: &pixels,
            width: w,
            height: h,
            bitsPerComponent: 8,
            bytesPerRow: bytesPerRow,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else {
            return nil
        }
        ctx.draw(source, in: CGRect(x: 0, y: 0, width: w, height: h))

        var by = 0
        while by < h {
            let yEnd = min(h, by + blockSize)
            var bx = 0
            while bx < w {
                let xEnd = min(w, bx + blockSize)
                var sumR = 0
                var sumG = 0
                var sumB = 0
                var sumA = 0
                var count = 0

                for y in by..<yEnd {
                    let row = y * bytesPerRow
                    for x in bx..<xEnd {
                        let i = row + x * 4
                        sumR += Int(pixels[i])
                        sumG += Int(pixels[i + 1])
                        sumB += Int(pixels[i + 2])
                        sumA += Int(pixels[i + 3])
                        count += 1
                    }
                }

                let avgR = UInt8(sumR / count)
                let avgG = UInt8(sumG / count)
                let avgB = UInt8(sumB / count)
                let avgA = UInt8(sumA / count)

                for y in by..<yEnd {
                    let row = y * bytesPerRow
                    for x in bx..<xEnd {
                        let i = row + x * 4
                        pixels[i] = avgR
                        pixels[i + 1] = avgG
                        pixels[i + 2] = avgB
                        pixels[i + 3] = avgA
                    }
                }
                bx += blockSize
            }
            by += blockSize
        }

        return ctx.makeImage()
    }

    /// 降采样至 1/4 + 两遍可分离滑动窗口盒式模糊 + 双线性放大。
    public static func createBlurImage(from source: CGImage, radius: Int = 6) -> CGImage? {
        let w = max(1, source.width)
        let h = max(1, source.height)
        let sw = max(4, w / 4)
        let sh = max(4, h / 4)
        let sBytesPerRow = sw * 4
        var bufA = [UInt8](repeating: 0, count: sh * sBytesPerRow)
        var bufB = [UInt8](repeating: 0, count: sh * sBytesPerRow)
        let colorSpace = CGColorSpace(name: CGColorSpace.sRGB) ?? CGColorSpaceCreateDeviceRGB()

        guard let smallCtx = CGContext(
            data: &bufA,
            width: sw,
            height: sh,
            bitsPerComponent: 8,
            bytesPerRow: sBytesPerRow,
            space: colorSpace,
            bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ) else {
            return nil
        }
        smallCtx.interpolationQuality = .medium
        smallCtx.draw(source, in: CGRect(x: 0, y: 0, width: sw, height: sh))

        let r = max(2, min(16, radius))
        for _ in 0..<2 {
            boxBlurHorizontal(src: bufA, dst: &bufB, w: sw, h: sh, r: r)
            boxBlurVertical(src: bufB, dst: &bufA, w: sw, h: sh, r: r)
        }

        guard let blurredSmall = smallCtx.makeImage(),
              let fullCtx = CGContext(
                  data: nil,
                  width: w,
                  height: h,
                  bitsPerComponent: 8,
                  bytesPerRow: w * 4,
                  space: colorSpace,
                  bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
              ) else {
            return nil
        }
        fullCtx.interpolationQuality = .high
        fullCtx.draw(blurredSmall, in: CGRect(x: 0, y: 0, width: w, height: h))
        return fullCtx.makeImage()
    }

    private static func boxBlurHorizontal(src: [UInt8], dst: inout [UInt8], w: Int, h: Int, r: Int) {
        let win = r * 2 + 1
        let bpr = w * 4
        for y in 0..<h {
            let row = y * bpr
            var sumR = 0, sumG = 0, sumB = 0, sumA = 0
            for i in -r...r {
                let x = max(0, min(w - 1, i))
                let idx = row + x * 4
                sumR += Int(src[idx]); sumG += Int(src[idx + 1]); sumB += Int(src[idx + 2]); sumA += Int(src[idx + 3])
            }
            for x in 0..<w {
                let out = row + x * 4
                dst[out] = UInt8(sumR / win)
                dst[out + 1] = UInt8(sumG / win)
                dst[out + 2] = UInt8(sumB / win)
                dst[out + 3] = UInt8(sumA / win)

                let ox = max(0, min(w - 1, x - r))
                let ix = max(0, min(w - 1, x + r + 1))
                let oi = row + ox * 4
                let ii = row + ix * 4
                sumR += Int(src[ii]) - Int(src[oi])
                sumG += Int(src[ii + 1]) - Int(src[oi + 1])
                sumB += Int(src[ii + 2]) - Int(src[oi + 2])
                sumA += Int(src[ii + 3]) - Int(src[oi + 3])
            }
        }
    }

    private static func boxBlurVertical(src: [UInt8], dst: inout [UInt8], w: Int, h: Int, r: Int) {
        let win = r * 2 + 1
        let bpr = w * 4
        for x in 0..<w {
            var sumR = 0, sumG = 0, sumB = 0, sumA = 0
            for i in -r...r {
                let y = max(0, min(h - 1, i))
                let idx = y * bpr + x * 4
                sumR += Int(src[idx]); sumG += Int(src[idx + 1]); sumB += Int(src[idx + 2]); sumA += Int(src[idx + 3])
            }
            for y in 0..<h {
                let out = y * bpr + x * 4
                dst[out] = UInt8(sumR / win)
                dst[out + 1] = UInt8(sumG / win)
                dst[out + 2] = UInt8(sumB / win)
                dst[out + 3] = UInt8(sumA / win)

                let oy = max(0, min(h - 1, y - r))
                let iy = max(0, min(h - 1, y + r + 1))
                let oi = oy * bpr + x * 4
                let ii = iy * bpr + x * 4
                sumR += Int(src[ii]) - Int(src[oi])
                sumG += Int(src[ii + 1]) - Int(src[oi + 1])
                sumB += Int(src[ii + 2]) - Int(src[oi + 2])
                sumA += Int(src[ii + 3]) - Int(src[oi + 3])
            }
        }
    }
}
