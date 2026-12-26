import Foundation
import Testing
import UIKit

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct AlbumStoreTests {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
    private let library = AlbumLibrary()

    private func opened(_ id: Album.ID = "summer") async -> AlbumStore {
        let store = AlbumStore(library: library, covers: AlbumCovers(folder: folder))
        await store.open(id)
        return store
    }

    @Test func removedPhotosLeaveBeforeTheLibraryIsReadAgain() async {
        let store = await opened()
        #expect(await store.remove(["2-1"], from: "summer"))
        #expect(store.opened?.photos?.photos.map(\.id) == ["3-1", "1-1"])
    }

    @Test func keepsPhotosWhenRemovingFails() async {
        let store = await opened()
        library.fails = true
        #expect(await !store.remove(["2-1"], from: "summer"))
        #expect(store.opened?.photos?.photos.count == 3)
    }

    /// 사진 앱에서 다시 넣은 사진은 다시 보인다.
    @Test func showsAPhotoThatWasPutBack() async {
        let store = await opened()
        store.drop(["2-1"])
        #expect(store.opened?.photos?.photos.count == 2)
        await store.chooseCover(nil, for: "summer")
        #expect(store.opened?.photos?.photos.count == 3)
    }

    /// 빼기 전에 시작한 읽기가 늦게 끝나도 뺀 사진이 되살아나지 않는다.
    @Test func aReadFromBeforeRemovingDoesNotBringThePhotoBack() async {
        let store = await opened()
        library.holds = true
        let reading = Task { await store.chooseCover(nil, for: "summer") }
        await until { library.held != nil }
        store.drop(["2-1"])
        library.held?.resume()
        await reading.value
        #expect(store.opened?.photos?.photos.map(\.id) == ["3-1", "1-1"])
    }

    @Test func coversStayOutOfBackupsUntilTheAlbumIsDeletedHere() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let store = await opened()
        await store.chooseCover("1-1", for: "summer")
        #expect(store.opened?.album?.strip.first?.id == "1-1")
        #expect(AlbumCovers(folder: folder).chosen == ["summer": "1-1"])
        #expect(try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true)

        // 고른 사진이 보이지 않아도 기록은 남는다.
        library.photos = [.taken(day: 3, hour: 1)]
        await store.chooseCover("1-1", for: "summer")
        #expect(store.opened?.album?.hasChosenCover == false)
        #expect(AlbumCovers(folder: folder).chosen == ["summer": "1-1"])

        library.answer = .cancelled
        await store.delete("summer")
        #expect(AlbumCovers(folder: folder).chosen == ["summer": "1-1"])
        #expect(!store.hasFailed)

        library.answer = .deleted
        await store.delete("summer")
        #expect(AlbumCovers(folder: folder).chosen.isEmpty)
        #expect(store.opened?.isGone == true)
    }

    @Test func tellsWhenAnAlbumCouldNotBeChanged() async {
        let store = await opened()
        library.fails = true
        await store.rename("summer", to: "바다")
        #expect(store.hasFailed)
    }

    /// 먼저 시작한 읽기가 늦게 끝나도 나중에 연 앨범을 덮지 않는다.
    @Test func aLateAnswerDoesNotReplaceTheAlbumOpenedAfterIt() async {
        library.holds = true
        let store = AlbumStore(library: library, covers: AlbumCovers(folder: folder))
        let first = Task { await store.open("other") }
        await until { library.held != nil }
        library.holds = false
        await store.open("summer")
        library.held?.resume()
        await first.value
        #expect(store.opened?.id == "summer")
        #expect(store.opened?.photos?.photos.count == 3)
    }
}

private final class AlbumLibrary: PhotoLibrary {
    var photos: [Photo] = [3, 2, 1].map { .taken(day: $0, hour: 1) }
    var ids: Set<Album.ID> = ["summer", "other"]
    var fails = false
    var answer = DeleteResult.deleted
    var holds = false
    var held: CheckedContinuation<Void, Never>?
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    private func album(_ id: Album.ID, cover: Photo.ID?) -> Album {
        let chosen = photos.first { $0.id == cover }
        return Album(
            id: id, kind: .mine, name: id, count: photos.count, strip: [chosen].compactMap(\.self) + photos.filter { $0.id != chosen?.id },
            hasChosenCover: chosen != nil, abilities: AlbumAbilities())
    }

    func places() async -> [Photo.ID: Place] { [:] }
    func albums(covers: [Album.ID: Photo.ID]) async -> [Album] { ids.sorted().map { album($0, cover: covers[$0]) } }
    func contents(of id: Album.ID, cover: Photo.ID?) async -> AlbumContents? {
        if holds { await withCheckedContinuation { held = $0 } }
        return ids.contains(id) ? AlbumContents(album: album(id, cover: cover), photos: photos) : nil
    }
    func rename(_: Album.ID, to _: String) async -> Bool { !fails }
    func remove(_: [Photo.ID], from _: Album.ID) async -> Bool { !fails }
    func deleteAlbum(_ id: Album.ID) async -> DeleteResult {
        if case .deleted = answer { ids.remove(id) }
        return answer
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { photos }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func image(of _: Photo.ID, _: LargeImage) -> AsyncStream<ImageStep> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> { AsyncStream { $0.finish() } }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] { [:] }
    func setFavorite(_: Bool, of _: [Photo.ID]) async -> Bool { true }
    func delete(_: [Photo.ID]) async -> DeleteResult { .failed }
}
