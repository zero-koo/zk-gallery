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

    /// 넘기면 앞뒤 장이 생기고 사라진다. 그 가운데 받아도 되는 것은 멈춘 한 장뿐이다.
    @Test func onlyThePhotoBeingSeenMayDownload() async {
        let library = AskedLibrary()
        let photos = [5, 4, 3, 2].map { Photo.taken(day: $0, hour: 1) }
        let pager = PhotoPagerView(library: library)
        pager.frame = CGRect(x: 0, y: 0, width: 400, height: 800)
        var pages = ViewerPages(photos, current: "4-1")
        pager.show(pages)
        pager.layoutIfNeeded()
        while Set(library.asked.map(\.photo)).count < 3 { await Task.yield() }
        #expect(Set(library.asked.filter(\.mayDownload).map(\.photo)) == ["4-1"])

        library.asked = []
        pager.move(to: 1.4)
        pager.move(to: 1.9)
        while library.asked.isEmpty { await Task.yield() }
        #expect(library.asked.filter(\.mayDownload).isEmpty)

        pages.turn(to: 2)
        pager.move(to: 2)
        pager.scrollViewDidEndDecelerating(UIScrollView())
        while !library.asked.contains(where: \.mayDownload) { await Task.yield() }
        #expect(Set(library.asked.filter(\.mayDownload).map(\.photo)) == ["3-1"])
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

private final class AskedLibrary: PhotoLibrary {
    var asked: [(photo: Photo.ID, mayDownload: Bool)] = []
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    func image(of photo: Photo.ID, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
        asked.append((photo, wanted.mayDownload))
        return AsyncStream { $0.finish() }
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { [] }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> { AsyncStream { $0.finish() } }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: Photo.ID) async -> PhotoAbilities { PhotoAbilities() }
    func setFavorite(_: Bool, of _: Photo.ID) async -> Bool { true }
    func delete(_: Photo.ID) async -> DeleteResult { .failed }
}
