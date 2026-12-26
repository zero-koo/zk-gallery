import Foundation
import Photos
import Synchronization
import Testing
import UIKit

@testable import Gallery

struct PhotoStoreTests {
    @Test(.timeLimit(.minutes(1))) func followsAddedAndDeletedPhotos() async {
        let library = ListLibrary([.taken(day: 1, hour: 1)])
        let store = PhotoStore()
        let following = Task { await store.follow(library) }
        await until { store.photos?.photos.map(\.id) == ["1-1"] }

        library.list = [.taken(day: 1, hour: 1), .taken(day: 2, hour: 5)]
        await until { store.photos?.photos.map(\.id) == ["2-5", "1-1"] }

        library.list = [.taken(day: 2, hour: 5)]
        await until { store.photos?.photos.map(\.id) == ["2-5"] }
        following.cancel()
    }

    /// 지우기 전에 읽기 시작한 목록이 늦게 와도 지운 사진이 되살아나지 않는다.
    @Test(.timeLimit(.minutes(1))) func dropsDeletedPhotosUntilTheyAreRestored() async {
        let photos: [Photo] = [.taken(day: 2, hour: 5), .taken(day: 1, hour: 1)]
        let library = ListLibrary(photos)
        let store = PhotoStore()
        let following = Task { await store.follow(library) }
        await until { store.photos?.photos.count == 2 }

        library.holds = true
        library.list = photos
        await until { library.held != nil }
        store.remove(["2-5"])
        #expect(store.photos?.photos.map(\.id) == ["1-1"])
        library.holds = false
        library.held?.resume()
        library.list = [photos[1]] + [.taken(day: 1, hour: 0)]
        await until { store.photos?.photos.map(\.id) != ["1-1"] }
        #expect(store.photos?.photos.map(\.id) == ["1-1", "1-0"])

        library.list = photos
        await until { store.photos?.photos.map(\.id) == ["2-5", "1-1"] }
        following.cancel()
    }

    @Test(
        .timeLimit(.minutes(1)),
        arguments: [
            UIApplication.significantTimeChangeNotification, .NSSystemTimeZoneDidChange, NSLocale.currentLocaleDidChangeNotification,
        ])
    func readsAgainWhenTheClockChanges(name: Notification.Name) async {
        let library = ListLibrary([])
        let store = PhotoStore()
        let following = Task { await store.follow(library) }
        await until { store.photos != nil }

        library.unannounced = [.taken(day: 1, hour: 1)]
        await until {
            NotificationCenter.default.post(name: name, object: nil)
            return store.photos?.photos.map(\.id) == ["1-1"]
        }
        following.cancel()
    }

    @Test func thumbnailsNeverComeFromICloud() async {
        let manager = RecordingImageManager()
        let thumbnails = PhotoKitThumbnails(manager: manager, find: { _ in PHAsset() })
        var images = 0
        for await _ in thumbnails.images(of: "1-1", side: 80) { images += 1 }

        #expect(images == 1)
        #expect(manager.asked.withLock { $0 } == [.init(usesInternet: false, delivery: .opportunistic)])
    }

    private func until(_ condition: () -> Bool) async {
        while !condition() { await Task.yield() }
    }
}

/// 무엇을 청했는지 적고 그림 한 장을 준다.
private nonisolated final class RecordingImageManager: PHImageManager, @unchecked Sendable {
    struct Asked: Equatable {
        let usesInternet: Bool
        /// 한 번만 주는 방식은 원본이 iCloud 에만 있을 때 그림이 없을 수 있다.
        let delivery: PHImageRequestOptionsDeliveryMode
    }

    let asked = Mutex<[Asked]>([])

    override func requestImage(
        for _: PHAsset, targetSize _: CGSize, contentMode _: PHImageContentMode, options: PHImageRequestOptions?,
        resultHandler: @escaping (UIImage?, [AnyHashable: Any]?) -> Void
    ) -> PHImageRequestID {
        asked.withLock {
            $0.append(.init(usesInternet: options?.isNetworkAccessAllowed ?? false, delivery: options?.deliveryMode ?? .opportunistic))
        }
        resultHandler(UIImage(), nil)
        return 1
    }
}

private final class ListLibrary: PhotoLibrary {
    var list: [Photo] { didSet { change.yield() } }
    /// 라이브러리가 알리지 않은 사진.
    var unannounced: [Photo] = []
    /// 읽은 목록을 [held] 를 풀 때까지 주지 않는다.
    var holds = false
    var held: CheckedContinuation<Void, Never>?
    let access = PhotoAccess.full
    let changes: AsyncStream<Void>
    private let change: AsyncStream<Void>.Continuation

    init(_ list: [Photo]) {
        self.list = list
        (changes, change) = AsyncStream.makeStream()
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] {
        let list = list + unannounced
        if holds { await withCheckedContinuation { held = $0 } }
        return list
    }
    func places() async -> [Photo.ID: Place] { [:] }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func image(of _: Photo.ID, _: LargeImage) -> AsyncStream<ImageStep> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> { AsyncStream { $0.finish() } }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] { [:] }
    func setFavorite(_: Bool, of _: [Photo.ID]) async -> Bool { true }
    func delete(_: [Photo.ID]) async -> DeleteResult { .deleted }
}
