import Foundation
import Testing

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
        model.share()
        await until { model.sharing.progress?.part == 0.5 }
        model.move(to: 2)

        #expect(model.sharing.isIdle)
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
}
