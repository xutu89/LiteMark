import CoreGraphics
import Foundation

public struct ImageViewportRect: Equatable {
    public let left: CGFloat
    public let top: CGFloat
    public let width: CGFloat
    public let height: CGFloat

    public var right: CGFloat { left + width }
    public var bottom: CGFloat { top + height }

    public var cgRect: CGRect {
        CGRect(x: left, y: top, width: width, height: height)
    }

    public func contains(x: CGFloat, y: CGFloat) -> Bool {
        x >= left && x <= right && y >= top && y <= bottom
    }
}

public enum CoordinateMapper {
    public static func computeFitRect(
        viewportWidth: CGFloat,
        viewportHeight: CGFloat,
        imageWidth: Int,
        imageHeight: Int
    ) -> ImageViewportRect {
        guard viewportWidth > 0, viewportHeight > 0, imageWidth > 0, imageHeight > 0 else {
            return ImageViewportRect(left: 0, top: 0, width: 0, height: 0)
        }
        let imageAspect = CGFloat(imageWidth) / CGFloat(imageHeight)
        let viewAspect = viewportWidth / viewportHeight

        if imageAspect > viewAspect {
            let drawWidth = viewportWidth
            let drawHeight = viewportWidth / imageAspect
            let top = (viewportHeight - drawHeight) / 2.0
            return ImageViewportRect(left: 0, top: top, width: drawWidth, height: drawHeight)
        } else {
            let drawHeight = viewportHeight
            let drawWidth = viewportHeight * imageAspect
            let left = (viewportWidth - drawWidth) / 2.0
            return ImageViewportRect(left: left, top: 0, width: drawWidth, height: drawHeight)
        }
    }

    public static func viewToNormalized(
        viewX: CGFloat,
        viewY: CGFloat,
        viewportWidth: CGFloat,
        viewportHeight: CGFloat,
        imageWidth: Int,
        imageHeight: Int
    ) -> NormalizedPoint? {
        let rect = computeFitRect(
            viewportWidth: viewportWidth,
            viewportHeight: viewportHeight,
            imageWidth: imageWidth,
            imageHeight: imageHeight
        )
        guard rect.width > 0, rect.height > 0, rect.contains(x: viewX, y: viewY) else {
            return nil
        }
        return NormalizedPoint(
            x: max(0, min(1, (viewX - rect.left) / rect.width)),
            y: max(0, min(1, (viewY - rect.top) / rect.height))
        )
    }

    public static func viewToNormalizedClamped(
        viewX: CGFloat,
        viewY: CGFloat,
        viewportWidth: CGFloat,
        viewportHeight: CGFloat,
        imageWidth: Int,
        imageHeight: Int
    ) -> NormalizedPoint {
        let rect = computeFitRect(
            viewportWidth: viewportWidth,
            viewportHeight: viewportHeight,
            imageWidth: imageWidth,
            imageHeight: imageHeight
        )
        guard rect.width > 0, rect.height > 0 else {
            return NormalizedPoint(x: 0, y: 0)
        }
        return NormalizedPoint(
            x: max(0, min(1, (viewX - rect.left) / rect.width)),
            y: max(0, min(1, (viewY - rect.top) / rect.height))
        )
    }

    /// 归一化坐标 (原点左上角) 转为 CoreGraphics 像素坐标 (原点左下角)。
    public static func normalizedToCGImage(
        point: NormalizedPoint,
        imageWidth: Int,
        imageHeight: Int
    ) -> CGPoint {
        let px = max(0, min(1, point.x)) * CGFloat(max(1, imageWidth))
        let py = (1.0 - max(0, min(1, point.y))) * CGFloat(max(1, imageHeight))
        return CGPoint(x: px, y: py)
    }

    public static func normalizedToView(
        point: NormalizedPoint,
        rect: ImageViewportRect
    ) -> CGPoint {
        CGPoint(
            x: rect.left + max(0, min(1, point.x)) * rect.width,
            y: rect.top + max(0, min(1, point.y)) * rect.height
        )
    }
}
