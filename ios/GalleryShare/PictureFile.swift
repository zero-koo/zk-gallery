import ImageIO
import UIKit
import UniformTypeIdentifiers

/// 다른 앱이 준 사진의 파일. 확장이 쓸 수 있는 메모리가 적어, 원본을 통째로 풀지 않고 보일 만큼만 읽는다.
nonisolated struct PictureFile {
    /// 바로 세운 너비와 높이.
    let size: CGSize
    private let source: CGImageSource
    private let pixels: CGSize
    private let orientation: UIImage.Orientation
    /// 잘라서 그리면 그 둘레만 푸는 형식인지. 다른 형식은 조금만 그려도 전체를 푼다.
    private let opensInParts: Bool

    /// 한꺼번에 푸는 그림이 쓸 수 있는 메모리. 가장 큰 아이패드의 스크린샷까지 원본대로 푼다. 값과 까닭은 docs/specs/performance.md 에 있다.
    static let mostBytes: CGFloat = 23_000_000

    init?(_ file: URL) {
        let options = [kCGImageSourceShouldCache: false] as CFDictionary
        guard let source = CGImageSourceCreateWithURL(file as CFURL, options),
            let facts = CGImageSourceCopyPropertiesAtIndex(source, 0, options) as? [CFString: Any],
            let width = facts[kCGImagePropertyPixelWidth] as? Double, let height = facts[kCGImagePropertyPixelHeight] as? Double,
            width > 0, height > 0
        else { return nil }
        self.source = source
        pixels = CGSize(width: width, height: height)
        orientation = .init(exif: facts[kCGImagePropertyOrientation] as? UInt32 ?? 1)
        size = orientation.isSideways ? CGSize(width: height, height: width) : pixels
        let type = (CGImageSourceGetType(source) as String?).flatMap { UTType($0) }
        opensInParts = [.jpeg, .heic, .heif].contains(type)
    }

    /// 사진의 [part] 를 [room] 픽셀 안에 다 들어가게 그린다. 원본보다 크게 그리지 않는다. 메모리를 너무 쓰는 그림이면 nil 이다.
    func image(part: CGRect?, in room: CGSize) -> UIImage? {
        let seen = (part ?? CGRect(x: 0, y: 0, width: 1, height: 1)).intersection(CGRect(x: 0, y: 0, width: 1, height: 1))
        let original = CGSize(width: seen.width * size.width, height: seen.height * size.height)
        let scale = min(room.width / original.width, room.height / original.height, 1)
        let drawn = CGSize(width: max((original.width * scale).rounded(), 1), height: max((original.height * scale).rounded(), 1))
        guard scale.isFinite, let whole = smallest(scale: scale, seen: seen.width * seen.height) else { return nil }
        let lying = orientation.lying(seen)
        let cut = CGRect(
            x: lying.minX * CGFloat(whole.width), y: lying.minY * CGFloat(whole.height),
            width: lying.width * CGFloat(whole.width), height: lying.height * CGFloat(whole.height))
        guard let piece = part == nil ? whole : whole.cropping(to: cut),
            let context = CGContext(
                data: nil, width: Int(drawn.width), height: Int(drawn.height), bitsPerComponent: 8, bytesPerRow: 0,
                space: CGColorSpace(name: CGColorSpace.displayP3)!,
                bitmapInfo: CGImageAlphaInfo.noneSkipFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue)
        else { return nil }
        context.translateBy(x: 0, y: drawn.height)
        context.scaleBy(x: 1, y: -1)
        UIGraphicsPushContext(context)
        UIImage(cgImage: piece, scale: 1, orientation: orientation).draw(in: CGRect(origin: .zero, size: drawn))
        UIGraphicsPopContext()
        return context.makeImage().map { UIImage(cgImage: $0) }
    }

    /// [scale] 로 줄여 그려도 흐리지 않은 가장 작은 그림. 아직 풀지 않은 것이다.
    /// 한꺼번에 풀기에 크면 더 줄인다. 조금 흐려도 꺼지는 것보다 낫다.
    private func smallest(scale: CGFloat, seen: CGFloat) -> CGImage? {
        let steps = [1, 2, 4, 8]
        let sharp = steps.last { CGFloat($0) * scale <= 1 } ?? 1
        for step in steps where step >= sharp {
            // 줄여 읽지 못하는 그림은 단계와 상관없이 원본의 크기로 온다.
            let options = [kCGImageSourceShouldCache: false, kCGImageSourceSubsampleFactor: step] as [CFString: Any]
            guard let image = CGImageSourceCreateImageAtIndex(source, 0, options as CFDictionary) else { return nil }
            let opened = CGFloat(image.bytesPerRow * image.height) * (opensInParts ? seen : 1)
            if opened <= Self.mostBytes { return image }
        }
        return nil
    }
}

nonisolated extension UIImage.Orientation {
    /// EXIF 에 적힌 1 부터 8 까지의 값.
    fileprivate init(exif: UInt32) {
        self =
            switch CGImagePropertyOrientation(rawValue: exif) ?? .up {
            case .up: .up
            case .upMirrored: .upMirrored
            case .down: .down
            case .downMirrored: .downMirrored
            case .leftMirrored: .leftMirrored
            case .right: .right
            case .rightMirrored: .rightMirrored
            case .left: .left
            }
    }

    fileprivate var isSideways: Bool { [.left, .right, .leftMirrored, .rightMirrored].contains(self) }

    /// 바로 세운 사진의 한 곳이 파일에서는 어디인지. 너비와 높이가 1 이다.
    fileprivate func lying(_ up: CGRect) -> CGRect {
        let (x, y, farX, farY) = (up.minX, up.minY, 1 - up.maxX, 1 - up.maxY)
        return switch self {
        case .up: up
        case .upMirrored: CGRect(x: farX, y: y, width: up.width, height: up.height)
        case .down: CGRect(x: farX, y: farY, width: up.width, height: up.height)
        case .downMirrored: CGRect(x: x, y: farY, width: up.width, height: up.height)
        case .leftMirrored: CGRect(x: y, y: x, width: up.height, height: up.width)
        case .right: CGRect(x: y, y: farX, width: up.height, height: up.width)
        case .rightMirrored: CGRect(x: farY, y: farX, width: up.height, height: up.width)
        case .left: CGRect(x: farY, y: x, width: up.height, height: up.width)
        @unknown default: up
        }
    }
}
