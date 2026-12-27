import Foundation
import Testing

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct SelectionTests {
    private let photos: [Photo] = [5, 4, 3].map { .taken(day: $0, hour: 1) }
    private let library = SlowLibrary()
    private let selection: Selection

    init() {
        selection = Selection(library: library)
        selection.update(to: photos)
    }

    @Test func startsEmptyAndEndsWithTheLastPhoto() {
        selection.start()
        #expect(selection.chosen == [])
        selection.toggle("5-1")
        selection.toggle("4-1")
        selection.toggle("5-1")
        #expect(selection.chosen == ["4-1"])
        selection.toggle("4-1")
        #expect(!selection.isOn)
    }

    @Test func forgetsPhotosThatAreGone() {
        selection.choose(["5-1", "4-1"])
        selection.update(to: [photos[1], photos[2]])
        #expect(selection.chosen == ["4-1"])
        selection.update(to: [photos[2]])
        #expect(!selection.isOn)
    }

    @Test func endsWhenNothingIsLeftToSelect() {
        selection.start()
        selection.update(to: [])
        #expect(!selection.isOn)
    }

    @Test func staysEmptyWhenOtherPhotosChange() {
        selection.start()
        selection.update(to: [photos[2]])
        #expect(selection.chosen == [])
    }

    @Test func choosesAgainWhatIsLeftAfterComingBack() {
        let held = HeldChoice(photos: ["5-1", "4-1"], sheet: PhotoSheet(kind: .addToAlbum, photos: ["5-1", "4-1"]))
        let selection = Selection(library: library, restored: held)
        #expect(selection.held == held)
        selection.update(to: [photos[1], photos[2]])
        #expect(selection.chosen == ["4-1"])
        #expect(selection.sheet?.photos == ["4-1"])
    }

    // MARK: 태그

    /// 보던 태그를 떼면 사진이 격자에서 빠진다. 판을 닫을 때까지는 다시 달 수 있다.
    @Test func keepsTheChosenPhotosUntilTheTagSheetCloses() async {
        selection.choose(["5-1", "4-1"])
        await selection.open(.tags)
        #expect(selection.sheet?.photos == ["5-1", "4-1"])
        selection.update(to: [])
        #expect(selection.chosen == ["5-1", "4-1"])
        #expect(selection.sheet != nil)
        selection.sheet = nil
        #expect(!selection.isOn)
    }

    /// 보던 태그를 떼고 앱을 나가면 고른 사진이 돌아온 격자에 없다.
    @Test func reopensTheTagSheetWithThePhotosItHad() {
        let sheet = PhotoSheet(kind: .tags, photos: ["5-1"])
        let selection = Selection(library: library, restored: HeldChoice(photos: ["5-1", "4-1"], sheet: sheet))
        selection.update(to: [photos[2]])
        #expect(selection.sheet == sheet)
        #expect(selection.chosen == ["5-1", "4-1"])
        selection.sheet = nil
        #expect(!selection.isOn)
    }

    @Test func endingClosesTheTagSheet() async {
        selection.choose(["5-1"])
        await selection.open(.tags)
        selection.end()
        #expect(selection.sheet == nil)
        selection.update(to: [photos[1]])
        selection.choose(["5-1", "4-1"])
        #expect(selection.chosen == ["4-1"])
    }

    @Test func leavesOutPhotosThatCannotBeTaggedAndSaysSoAfterTheSheet() async {
        library.fixed = ["4-1"]
        selection.choose(["5-1", "4-1"])
        await selection.open(.tags)
        #expect(selection.sheet?.photos == ["5-1"])
        #expect(selection.notice == nil)
        selection.sheet = nil
        #expect(selection.notice?.text == .tagImpossible(1))

        library.fixed = ["5-1", "4-1"]
        await selection.open(.tags)
        #expect(selection.sheet == nil)
        #expect(selection.notice?.text == .tagImpossible(2))
    }

    // MARK: 지우기

    @Test func asksOnceForAllAndKeepsThemWhenCancelled() async {
        selection.choose(["5-1", "3-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        // 답을 기다리는 동안 다시 눌러도 또 묻지 않는다.
        await selection.delete()
        library.answer?.resume(returning: .cancelled)
        await deleting.value

        #expect(library.deletes == [["5-1", "3-1"]])
        #expect(selection.chosen == ["5-1", "3-1"])
        #expect(selection.notice?.text.key == "notDeleted")
    }

    @Test func keepsOnlyWhatCannotBeDeleted() async {
        library.fixed = ["4-1"]
        var dropped: Set<Photo.ID> = []
        let selection = Selection(library: library) { dropped = $0 }
        selection.update(to: photos)
        selection.choose(["5-1", "4-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        #expect(dropped.isEmpty)
        library.answer?.resume(returning: .deleted)
        await deleting.value

        #expect(dropped == ["5-1"])
        #expect(library.deletes == [["5-1"]])
        #expect(selection.chosen == ["4-1"])
        #expect(selection.notice?.text == .deleteImpossible(1))
    }

    @Test func asksNothingWhenNoneCanBeDeleted() async {
        library.fixed = ["4-1"]
        selection.choose(["4-1"])
        await selection.delete()
        #expect(library.deletes.isEmpty)
        #expect(selection.chosen == ["4-1"])
        #expect(selection.notice?.text == .deleteImpossible(1))
    }

    @Test func dropsAnAnswerThatComesAfterThePhotosAreGone() async {
        selection.choose(["5-1", "4-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        selection.update(to: [photos[2]])
        #expect(!selection.isOn)

        selection.choose(["3-1"])
        library.answer?.resume(returning: .failed)
        await deleting.value
        #expect(selection.chosen == ["3-1"])
        #expect(selection.notice == nil)
    }

    @Test func saysWhatWasLeftWhenThePhotosAreGoneBeforeTheAnswer() async {
        library.fixed = ["4-1"]
        selection.choose(["5-1", "4-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        selection.update(to: [photos[1], photos[2]])
        #expect(selection.chosen == ["4-1"])
        #expect(selection.notice?.text == .deleteImpossible(1))
        library.answer?.resume(returning: .deleted)
        await deleting.value
    }

    @Test func aLateAnswerDoesNotEndTheNextSelection() async {
        selection.choose(["5-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        selection.end()
        selection.start()
        library.answer?.resume(returning: .deleted)
        await deleting.value
        #expect(selection.chosen == [])
    }

    @Test func saysSoWhenDeletingFails() async {
        selection.choose(["5-1"])
        let deleting = Task { await selection.delete() }
        await until { library.answer != nil }
        library.answer?.resume(returning: .failed)
        await deleting.value
        #expect(selection.chosen == ["5-1"])
        #expect(selection.notice?.text.key == "deleteFailed")
    }

    @Test func doesNotTakeBackAPhotoThatIsGone() {
        selection.choose(["5-1", "4-1"])
        selection.update(to: [photos[1], photos[2]])
        // 끌기는 시작할 때 고른 것을 들고 있다.
        selection.choose(["5-1", "4-1", "3-1"])
        #expect(selection.chosen == ["4-1", "3-1"])
    }

    // MARK: 즐겨찾기

    @Test func saysSoWhenTheStarCannotBeChanged() async {
        selection.choose(["5-1"])
        await selection.setFavorite(true)
        #expect(selection.chosen == ["5-1"])
        #expect(selection.notice?.text.key == "favoriteNotChanged")
    }

    @Test func changesTheFavoritesItCanAndCountsTheRest() async {
        library.changesFavorites = true
        library.fixed = ["3-1"]
        selection.choose(["5-1", "4-1", "3-1"])
        await selection.setFavorite(true)
        #expect(library.favorites == [["5-1", "4-1"]])
        #expect(selection.chosen?.count == 3)
        #expect(selection.notice?.text == .favoriteImpossible(1))
    }

    // MARK: 공유

    @Test func sharesAllOriginalsAtOnce() async {
        library.originals = ["5-1": .file(file("a")), "4-1": .file(file("b"))]
        selection.choose(["4-1", "5-1"])
        selection.share()
        await until { selection.sharing.ready != nil }
        #expect(selection.sharing.ready?.urls == [file("a"), file("b")])
        #expect(selection.chosen?.count == 2)
        selection.sharing.ready = nil
        #expect(selection.sharing.isIdle)
    }

    @Test func asksBeforeSharingWithoutTheOnesNotReceived() async {
        library.originals = ["5-1": .failed, "4-1": .file(file("b")), "3-1": .failed]
        selection.choose(["5-1", "4-1", "3-1"])
        selection.share()
        await until { selection.sharing.incomplete != nil }
        #expect(selection.sharing.incomplete?.missing == 2)
        #expect(selection.sharing.ready == nil)
        selection.sharing.sendRest()
        #expect(selection.sharing.ready?.urls == [file("b")])
    }

    @Test(arguments: [true, false]) func removesTheReceivedWhenCancelledOrEnded(ends: Bool) async throws {
        library.originals = ["5-1": .file(try written("a"))]
        selection.choose(["5-1", "4-1"])
        selection.share()
        // 두 장 가운데 한 장을 받고 둘째는 반을 받았다.
        await until { selection.sharing.progress?.part == 0.75 }
        if ends { selection.end() } else { selection.sharing.stop() }

        #expect(selection.sharing.isIdle)
        #expect(selection.chosen?.count == (ends ? nil : 2))
        await until { library.isShareStopped && !exists("a") }
        #expect(selection.sharing.isIdle)
    }

    @Test func removesTheReceivedWhenTheRestIsNotSent() async throws {
        library.originals = ["5-1": .file(try written("a")), "4-1": .failed]
        selection.choose(["5-1", "4-1"])
        selection.share()
        await until { selection.sharing.incomplete != nil }
        #expect(exists("a"))
        selection.sharing.stop()
        #expect(!exists("a"))
        #expect(selection.chosen?.count == 2)
    }

    /// 첫 값이 오지 않아도 취소할 수 있게 진행을 보인다.
    @Test func showsProgressEvenWhenNothingComes() async {
        library.staysSilent = true
        selection.choose(["5-1"])
        selection.share()
        #expect(selection.sharing.progress == nil)
        while selection.sharing.progress == nil { try? await Task.sleep(for: .milliseconds(20)) }
        #expect(selection.sharing.progress == .init(part: 0, isFromCloud: false))
    }

    @Test func saysSoWhenNothingWasReceived() async {
        library.originals = ["5-1": .failed]
        selection.choose(["5-1"])
        selection.share()
        await until { selection.notice != nil }
        #expect(selection.notice?.text.key == "shareFailed")
        #expect(selection.sharing.incomplete == nil)
    }

    @Test func doesNotShareTooMany() {
        let many = (0...Selection.mostShared).map { Photo.taken(day: 1, hour: $0) }
        selection.update(to: many)
        selection.choose(Set(many.map(\.id)))
        selection.share()
        #expect(selection.sharing.isIdle)
        #expect(selection.chosen?.count == 501)
        #expect(selection.notice?.text == .tooManyToShare(500))
    }

    private let folder = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
    private func written(_ name: String) throws -> URL {
        let file = file(name)
        try FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        try Data([1]).write(to: file)
        return file
    }
    private func exists(_ name: String) -> Bool { FileManager.default.fileExists(atPath: file(name).path) }
    private func file(_ name: String) -> URL { folder.appending(path: name).appending(path: "photo.jpg") }
}

struct DragSelectTests {
    private let photos = PhotosByDay.days([20: 6, 10: 1, 5: 4])
    private var ids: [Photo.ID] { photos.photos.map(\.id) }

    private func drag(from place: Int, base: Set<Photo.ID> = []) -> DragSelect {
        DragSelect(from: ids[place], base: base, finger: CGPoint(x: 100, y: 300))
    }

    @Test func choosesFromThePressedPhotoToTheFingerAndBack() {
        let drag = drag(from: 3, base: [ids[0]])
        #expect(drag.chosen(to: 7, in: photos) == Set(ids[3...7] + [ids[0]]))
        #expect(drag.chosen(to: 4, in: photos) == Set(ids[3...4] + [ids[0]]))
        // 되짚어 넘어가도 먼저 고른 것은 남는다.
        #expect(drag.chosen(to: 0, in: photos) == Set(ids[0...3]))
        #expect(drag.chosen(to: 3, in: photos) == [ids[0], ids[3]])
    }

    @Test func stopsWhenThePressedPhotoIsGone() {
        #expect(DragSelect(from: "gone", base: [], finger: .zero).chosen(to: 1, in: photos) == nil)
    }

    @Test func aTremblingFingerNeitherMovesNorScrolls() {
        var drag = drag(from: 0)
        drag.finger = CGPoint(x: 100, y: 590)
        drag.move(to: CGPoint(x: 104, y: 595))
        #expect(!drag.isDragging)
        #expect(drag.speed(in: 600, below: 0) == 0)
        drag.move(to: CGPoint(x: 100, y: 602))
        #expect(drag.speed(in: 600, below: 0) == 2400)
    }

    @Test func scrollsFasterCloserToTheEnds() {
        var drag = drag(from: 0)
        drag.move(to: CGPoint(x: 100, y: 200))
        #expect(drag.speed(in: 600, below: 0) == 0)
        drag.move(to: CGPoint(x: 100, y: 564))
        #expect(drag.speed(in: 600, below: 0) == 600)
        // 제목이 접혀 격자가 위로 자라면 손가락은 끝에서 멀어진다.
        #expect(drag.speed(in: 660, below: -60) == 600)
        #expect(drag.speed(in: 660, below: 0) == 0)
        drag.move(to: CGPoint(x: 100, y: -40))
        #expect(drag.speed(in: 600, below: 0) == -2400)
    }
}
