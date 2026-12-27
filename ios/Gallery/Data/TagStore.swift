import SwiftUI

/// 여러 화면이 나눠 쓰는 태그. 앱의 폴더에 담고, 바꿀 때마다 바로 적는다.
@Observable final class TagStore {
    /// 읽기 전이거나 읽지 못했으면 nil 이다.
    private(set) var book: TagBook?
    /// 담아 둔 것이 있는데 읽지 못했다. 덮어쓰지 않게 이때는 바꾸지도 못한다.
    private(set) var isUnreadable = false
    /// 마지막으로 센 목록. 아직 세지 않았으면 nil 이다.
    private(set) var tags: [Tag]?
    /// 격자로 연 태그.
    private(set) var opened: Opened?

    @ObservationIgnored private let folder: URL
    nonisolated static let file = "tags.json"

    struct Opened: Equatable {
        let id: Tag.ID
        let photos: PhotosByDay
    }

    init(folder: URL = AppFolder.url) {
        self.folder = folder
    }

    // MARK: 읽기

    func read() async {
        guard book == nil else { return }
        do {
            let saved = try await Self.load(from: folder)
            // 겹쳐 읽은 것이 먼저 끝나고 그 사이에 바꾼 것을 옛것으로 되돌리지 않는다.
            guard book == nil else { return }
            book = saved ?? TagBook()
            isUnreadable = false
        } catch {
            isUnreadable = book == nil
        }
    }

    @concurrent private static func load(from folder: URL) async throws -> TagBook? {
        try AppFolder.load(TagBook.self, from: file, in: folder)
    }

    /// 모든 사진을 한 번 보므로 목록을 보는 동안에만 센다.
    func count(in photos: PhotosByDay) async {
        guard let book else { return }
        let counted = await Self.count(book, in: photos)
        if !Task.isCancelled, counted != tags { tags = counted }
    }

    @concurrent private static func count(_ book: TagBook, in photos: PhotosByDay) async -> [Tag] { book.counted(in: photos.photos) }

    /// [photos] 가운데 그 태그와 아래의 태그를 단 것을 연다. 닫을 때 비우지 않는다. 밀려 나가는 격자가 빈 화면으로 바뀐다.
    func open(_ id: Tag.ID, in photos: PhotosByDay) async {
        // 방금 지운 태그의 격자도 밀려 나가는 중이다.
        guard let book, book[id] != nil else { return }
        let new = Opened(id: id, photos: await Self.photos(with: id, of: book, in: photos))
        if !Task.isCancelled, new != opened { opened = new }
    }

    @concurrent private static func photos(with id: Tag.ID, of book: TagBook, in photos: PhotosByDay) async -> PhotosByDay {
        let tagged = book.photos(with: id)
        return PhotosByDay(photos.photos.filter { tagged.contains($0.id) }, now: photos.today)
    }

    /// 연 태그의 사진. 아직 읽지 못했으면 nil 이다.
    func photos(with id: Tag.ID) -> PhotosByDay? { opened?.id == id ? opened?.photos : nil }

    // MARK: 고치기. 담지 못하면 바꾸지 않는다. 알리는 것은 부른 쪽이 한다.

    /// 없던 태그면 만들어 단다. 단 태그의 id 를 준다.
    func add(_ path: TagPath, to photos: Set<Photo.ID>) -> Tag.ID? { change { $0.add(path, to: photos) } }

    func set(_ id: Tag.ID, on photos: Set<Photo.ID>, isOn: Bool) -> Bool { change { $0.set(id, on: photos, isOn: isOn) } != nil }

    func rename(_ id: Tag.ID, to path: TagPath) -> Bool { change { $0.rename(id, to: path) } != nil }

    func delete(_ id: Tag.ID) -> Bool { change { $0.delete(id) } != nil }

    /// 사진 2만 장에 단 태그를 모두 적는 데 맥에서 0.01초쯤이라 화면 스레드에서 적는다. 돌아왔으면 담긴 것이다.
    private func change<Answer>(_ edit: (inout TagBook) -> Answer) -> Answer? {
        guard var new = book else { return nil }
        let answer = edit(&new)
        guard (try? AppFolder.save(new, to: Self.file, in: folder)) != nil else { return nil }
        book = new
        return answer
    }
}
