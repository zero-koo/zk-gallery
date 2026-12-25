import Photos
import Synchronization
import Testing
import UIKit

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct OpenedPhotosTests {
    @Test(arguments: [true, false]) func usesTheInternetOnlyWhenAllowed(_ mayDownload: Bool) async {
        let manager = AnsweringImageManager()
        _ = await steps(from: manager, mayDownload: mayDownload)
        #expect(manager.asked.withLock { $0 } == [mayDownload])
    }

    @Test func showsHowMuchHasComeAndThenTheImage() async {
        let steps = await steps(from: AnsweringImageManager(progress: [0.3, 1]))
        #expect(steps == ["receiving 0.3", "image"])
    }

    @Test func tellsAnOriginalLeftInICloudFromABrokenFile() async {
        let away = NSError(domain: PHPhotosErrorDomain, code: PHPhotosError.networkAccessRequired.rawValue)
        let broken = NSError(domain: PHPhotosErrorDomain, code: PHPhotosError.invalidResource.rawValue)

        #expect(await steps(from: AnsweringImageManager(info: [PHImageErrorKey: away])) == ["notReceived"])
        #expect(await steps(from: AnsweringImageManager(info: [PHImageResultIsInCloudKey: true])) == ["notReceived"])
        #expect(await steps(from: AnsweringImageManager(progress: [0.3], info: [PHImageErrorKey: broken])).last == "notReceived")
        #expect(await steps(from: AnsweringImageManager(info: [PHImageErrorKey: broken])) == ["broken"])
    }

    private func steps(from manager: PHImageManager, mayDownload: Bool = true) async -> [String] {
        let opened = OpenedPhotos(manager: manager, find: { _ in PHAsset() })
        var steps: [String] = []
        for await step in opened.image(of: "1-1", LargeImage(size: CGSize(width: 10, height: 10), mayDownload: mayDownload)) {
            switch step {
            case .image: steps.append("image")
            case .receiving(let part): steps.append("receiving \(part)")
            case .notReceived: steps.append("notReceived")
            case .broken: steps.append("broken")
            }
        }
        return steps
    }
}

/// [info] 가 있으면 그림 없이 그것만 준다.
private nonisolated final class AnsweringImageManager: PHImageManager, @unchecked Sendable {
    let asked = Mutex<[Bool]>([])
    private let progress: [Double]
    private let info: [AnyHashable: Any]?

    init(progress: [Double] = [], info: [AnyHashable: Any]? = nil) {
        self.progress = progress
        self.info = info
    }

    override func requestImage(
        for _: PHAsset, targetSize _: CGSize, contentMode _: PHImageContentMode, options: PHImageRequestOptions?,
        resultHandler: @escaping (UIImage?, [AnyHashable: Any]?) -> Void
    ) -> PHImageRequestID {
        asked.withLock { $0.append(options?.isNetworkAccessAllowed ?? false) }
        var stop = ObjCBool(false)
        for part in progress { options?.progressHandler?(part, nil, &stop, nil) }
        resultHandler(info == nil ? UIImage() : nil, info)
        return 1
    }
}
