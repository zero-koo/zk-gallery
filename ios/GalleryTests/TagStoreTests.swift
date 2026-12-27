import Foundation
import Testing

@testable import Gallery

struct TagStoreTests {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
    private var file: URL { folder.appending(path: TagStore.file) }

    private func opened() async -> TagStore {
        let store = TagStore(folder: folder)
        await store.read()
        return store
    }

    @Test func keepsTagsForTheNextLaunch() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let id = try #require(await opened().add(TagPath("가족/제주"), to: ["1", "2"]))
        let next = await opened()
        #expect(next.book?.inOrder.map(\.path.text) == ["가족", "가족/제주"])
        #expect(next.book?.photos(with: id) == ["1", "2"])
        #expect(next.set(id, on: ["1"], isOn: false))
        #expect(await opened().book?.photos(with: id) == ["2"])
    }

    /// 읽지 못한 것을 빈 것으로 보면 다음에 다는 태그가 담아 둔 것을 덮어쓴다.
    @Test func neverOverwritesWhatItCouldNotRead() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try Data("broken".utf8).write(to: file)
        let store = await opened()
        #expect(store.isUnreadable)
        #expect(store.add(TagPath("가족"), to: ["1"]) == nil)
        #expect(FileManager.default.contents(atPath: file.path) == Data("broken".utf8))

        try FileManager.default.removeItem(at: file)
        await store.read()
        #expect(!store.isUnreadable)
        #expect(store.book == TagBook())
    }

    @Test func changesNothingWhenItCannotBeSaved() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let store = await opened()
        let id = try #require(store.add(TagPath("가족"), to: ["1"]))
        // 폴더의 자리에 파일이 있으면 적을 수 없다.
        try FileManager.default.removeItem(at: folder)
        try Data().write(to: folder)
        #expect(!store.set(id, on: ["1"], isOn: false))
        #expect(!store.delete(id))
        #expect(store.book?.photos(with: id) == ["1"])
    }

    @Test func opensThePhotosOfATagAndWhatIsUnderIt() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let store = await opened()
        _ = store.add(TagPath("가족/제주"), to: ["4-1"])
        _ = store.add(TagPath("가족"), to: ["2-1", "gone"])
        let id = try #require(store.book?.inOrder.first?.id)
        #expect(store.photos(with: id) == nil)
        await store.open(id, in: PhotosByDay([5, 4, 3, 2].map { .taken(day: $0, hour: 1) }))
        #expect(store.photos(with: id)?.photos.map(\.id) == ["4-1", "2-1"])
        #expect(store.photos(with: UUID()) == nil)
        // 지운 태그의 격자는 밀려 나가는 동안 그대로다.
        #expect(store.delete(id))
        await store.open(id, in: PhotosByDay([]))
        #expect(store.photos(with: id)?.photos.count == 2)
    }
}
