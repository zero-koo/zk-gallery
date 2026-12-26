import ImageIO
import UIKit
import UniformTypeIdentifiers

/// 네 귀퉁이의 색이 다른 그림을 파일로 만든다. 왼쪽 위부터 빨강, 초록, 파랑, 흰색이다.
struct Picture {
    var width = 80
    var height = 40
    var type = UTType.png
    /// 파일에 적는 방향. 그림은 파일에 놓인 대로 그린다.
    var orientation = 1
    var isInterlaced = false

    func write(to folder: URL) throws -> URL {
        let file = folder.appending(path: UUID().uuidString).appendingPathExtension(for: type)
        let context = CGContext(
            data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpace(name: CGColorSpace.sRGB)!,
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
        let half = CGSize(width: width / 2, height: height / 2)
        for (index, color) in [UIColor.blue, .white, .red, .green].enumerated() {
            context.setFillColor(color.cgColor)
            context.fill(CGRect(origin: CGPoint(x: index % 2 * width / 2, y: index / 2 * height / 2), size: half))
        }
        let facts: [CFString: Any] = [
            kCGImagePropertyOrientation: orientation,
            kCGImagePropertyPNGDictionary: [kCGImagePropertyPNGInterlaceType: isInterlaced ? 1 : 0],
        ]
        let destination = CGImageDestinationCreateWithURL(file as CFURL, type.identifier as CFString, 1, nil)!
        CGImageDestinationAddImage(destination, context.makeImage()!, facts as CFDictionary)
        guard CGImageDestinationFinalize(destination) else { throw CocoaError(.fileWriteUnknown) }
        return file
    }
}

extension UIImage {
    /// 네 귀퉁이의 색. 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래의 차례다.
    var corners: String {
        let places = [(0.25, 0.25), (0.75, 0.25), (0.25, 0.75), (0.75, 0.75)]
        return places.map { color(x: $0.0, y: $0.1) }.joined()
    }

    private func color(x: Double, y: Double) -> String {
        var pixel: [UInt8] = [0, 0, 0, 0]
        let context = CGContext(
            data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: CGColorSpace(name: CGColorSpace.sRGB)!,
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)!
        let place = CGRect(x: Double(cgImage!.width) * x, y: Double(cgImage!.height) * y, width: 1, height: 1).integral
        context.draw(cgImage!.cropping(to: place)!, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        return switch pixel[..<3].map({ $0 > 128 }) {
        case [true, false, false]: "R"
        case [false, true, false]: "G"
        case [false, false, true]: "B"
        case [true, true, true]: "W"
        default: "?"
        }
    }
}

/// 테스트마다 쓰고 지우는 폴더.
final class Folder {
    let url = URL.temporaryDirectory.appending(path: "test-\(UUID().uuidString)", directoryHint: .isDirectory)

    init() throws { try FileManager.default.createDirectory(at: url, withIntermediateDirectories: true) }

    deinit { try? FileManager.default.removeItem(at: url) }
}
