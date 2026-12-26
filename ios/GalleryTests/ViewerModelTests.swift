import Foundation
import Testing
import UIKit

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct ViewerModelTests {
    private let photos: [Photo] = [5, 4, 3].map { .taken(day: $0, hour: 1) }

    @Test func movesOnWhenThePhotoIsGoneBeforeTheAnswer() async {
        let library = SlowLibrary()
        let model = ViewerModel(photos: photos, opened: "4-1", library: library)
        let deleting = Task { await model.delete() }
        await until { library.answer != nil }

        model.update(to: [photos[0], photos[2]])
        #expect(model.seenID == "3-1")

        // 늦게 온 답은 아무것도 바꾸지 않는다.
        library.answer?.resume(returning: .failed)
        await deleting.value
        #expect(model.seenID == "3-1")
        #expect(model.notice == nil)
    }

    @Test func staysWhenDeletingIsCancelled() async {
        let library = SlowLibrary()
        let model = ViewerModel(photos: photos, opened: "4-1", library: library)
        let deleting = Task { await model.delete() }
        await until { library.answer != nil }
        library.answer?.resume(returning: .cancelled)
        await deleting.value

        #expect(model.seenID == "4-1")
        #expect(model.notice?.text.key == "notDeleted")
    }

    @Test func showsARestoredPhotoAgain() async {
        let library = SlowLibrary()
        let model = ViewerModel(photos: photos, opened: "4-1", library: library)
        let deleting = Task { await model.delete() }
        await until { library.answer != nil }
        library.answer?.resume(returning: .deleted)
        await deleting.value
        #expect(model.seenID == "3-1")

        model.update(to: [photos[0], photos[2]])
        model.update(to: photos)
        #expect(model.pages.pages.map(\.id) == ["5-1", "4-1", "3-1"])
    }

    @Test func stopsSharingWhenTurningThePage() async {
        let library = SlowLibrary()
        let model = ViewerModel(photos: photos, opened: "4-1", library: library)
        model.startShare()
        await until { model.sharing == 0.5 }
        model.move(to: 2)

        #expect(model.sharing == nil)
        await until { library.isShareStopped }
    }

    @Test func putsTheStarBackWhenItCannotBeChanged() async {
        let model = ViewerModel(photos: photos, opened: "4-1", library: SlowLibrary())
        await model.setFavorite(true)
        #expect(!model.isFavorite)
        #expect(model.notice?.text.key == "favoriteNotChanged")
    }

    @Test func forgetsWhatCanBeDoneWhenThePhotoChanges() async {
        let library = SlowLibrary()
        let model = ViewerModel(photos: photos, opened: "4-1", library: library)
        await model.readAbilities()
        #expect(model.abilities.canDelete)
        let deleting = Task { await model.delete() }
        await until { library.answer != nil }
        library.answer?.resume(returning: .deleted)
        await deleting.value
        #expect(!model.abilities.canDelete)
    }

    @Test func staysInsideTheClusterItWasOpenedFrom() {
        let model = ViewerModel(photos: [photos[0], photos[2]], opened: "3-1", library: SlowLibrary(), stayingInside: true)
        model.update(to: photos)
        #expect(model.pages.pages.map(\.id) == ["5-1", "3-1"])
        #expect(model.seenID == "3-1")
    }

    private func until(_ condition: () -> Bool) async {
        while !condition() { await Task.yield() }
    }
}

/// 답을 테스트가 정한다.
private final class SlowLibrary: PhotoLibrary {
    var answer: CheckedContinuation<DeleteResult, Never>?
    private(set) var isShareStopped = false
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { [] }
    func places() async -> [Photo.ID: Place] { [:] }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func image(of _: Photo.ID, _: LargeImage) -> AsyncStream<ImageStep> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> {
        AsyncStream { continuation in
            continuation.yield(.receiving(0.5))
            continuation.onTermination = { _ in Task { @MainActor in self.isShareStopped = true } }
        }
    }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: Photo.ID) async -> PhotoAbilities { PhotoAbilities(canFavorite: true, canDelete: true) }
    func setFavorite(_: Bool, of _: Photo.ID) async -> Bool { false }
    func delete(_: Photo.ID) async -> DeleteResult { await withCheckedContinuation { answer = $0 } }
}
