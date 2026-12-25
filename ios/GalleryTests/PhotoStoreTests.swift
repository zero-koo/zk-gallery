import Foundation
import Photos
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

    @Test func thumbnailsNeverComeFromICloud() {
        #expect(!PhotoKitThumbnails.options.isNetworkAccessAllowed)
        // 한 번만 주는 방식은 원본이 iCloud 에만 있을 때 그림이 없을 수 있다.
        #expect(PhotoKitThumbnails.options.deliveryMode == .opportunistic)
    }

    private func until(_ condition: () -> Bool) async {
        while !condition() { await Task.yield() }
    }
}

private final class ListLibrary: PhotoLibrary {
    var list: [Photo] { didSet { change.yield() } }
    let access = PhotoAccess.full
    let changes: AsyncStream<Void>
    private let change: AsyncStream<Void>.Continuation

    init(_ list: [Photo]) {
        self.list = list
        (changes, change) = AsyncStream.makeStream()
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { list }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
}
