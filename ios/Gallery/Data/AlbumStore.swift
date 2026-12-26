import SwiftUI

/// 여러 화면이 나눠 쓰는 앨범의 목록과, 격자로 연 앨범.
@Observable final class AlbumStore {
    /// 아직 읽지 못했으면 nil 이다.
    private(set) var albums: [Album]?
    private(set) var opened: Opened?
    /// 앨범을 바꾸지 못했다고 알려야 한다.
    var hasFailed = false

    @ObservationIgnored private let library: any PhotoLibrary
    @ObservationIgnored private var covers: AlbumCovers
    /// 몇 번째 읽기인지. 겹쳐 읽으면 나중에 시작한 것만 쓴다.
    @ObservationIgnored private var round = 0
    /// 여기서 지웠거나 앨범에서 뺐고 아직 다시 읽지 않은 사진.
    @ObservationIgnored private var removed: Set<Photo.ID> = []

    struct Opened: Equatable {
        let id: Album.ID
        /// 읽기 전에는 목록의 것이다.
        fileprivate(set) var album: Album?
        /// 아직 읽지 못했으면 nil 이다.
        fileprivate(set) var photos: PhotosByDay?
        /// 다른 곳에서 앨범을 지웠다.
        fileprivate(set) var isGone = false
    }

    init(library: any PhotoLibrary, covers: AlbumCovers = AlbumCovers()) {
        self.library = library
        self.covers = covers
    }

    // MARK: 읽기

    func follow() async {
        await library.followChanges { await self.read() }
    }

    /// 닫을 때 비우지 않는다. 밀려 나가는 격자가 빈 화면으로 바뀐다.
    func open(_ album: Album.ID) async {
        guard album != opened?.id else { return }
        opened = Opened(id: album, album: albums?.first { $0.id == album })
        await read()
    }

    private func read() async {
        round += 1
        let (round, known, id) = (round, removed, opened?.id)
        let latest = await (contents: readOpened(id), albums: library.albums(covers: covers.chosen))
        guard round == self.round else { return }
        removed.subtract(known)
        if latest.albums != self.albums { self.albums = latest.albums }
        guard let id, id == opened?.id else { return }
        var new = Opened(id: id, album: latest.contents?.album, photos: latest.contents?.photos, isGone: latest.contents == nil)
        if !removed.isEmpty { new.photos = new.photos?.without(removed) }
        if new != opened { opened = new }
    }

    private func readOpened(_ id: Album.ID?) async -> (album: Album, photos: PhotosByDay)? {
        guard let id, let contents = await library.contents(of: id, cover: covers.chosen[id]) else { return nil }
        return (contents.album, await Self.byDay(contents.photos))
    }

    @concurrent private static func byDay(_ photos: [Photo]) async -> PhotosByDay { PhotosByDay(photos) }

    /// 지웠거나 뺀 사진을 다시 읽기를 기다리지 않고 연 앨범에서 뺀다.
    func drop(_ photos: Set<Photo.ID>) {
        guard let left = opened?.photos?.without(photos) else { return }
        removed.formUnion(photos)
        opened?.photos = left
    }

    // MARK: 고치기

    /// 만든 앨범의 id. 바로 열 수 있게 목록까지 읽는다. 만들지 못하면 nil 이고, 알리는 것은 부른 쪽이 한다.
    func create(named name: String) async -> Album.ID? {
        guard let id = await library.createAlbum(named: name) else { return nil }
        await read()
        return id
    }

    func rename(_ album: Album.ID, to name: String) async {
        await finish(library.rename(album, to: name))
    }

    /// iOS 가 사진은 남는다고 알리고 묻는다.
    func delete(_ album: Album.ID) async {
        switch await library.deleteAlbum(album) {
        case .deleted:
            covers.choose(nil, for: album)
            await finish(true)
        case .cancelled: break
        case .failed: await finish(false)
        }
    }

    /// 새로 들어간 장수. 이미 있던 사진은 세지 않는다. 넣지 못했으면 nil 이다.
    func add(_ photos: [Photo.ID], to album: Album.ID) async -> Int? {
        let added = await library.add(photos, to: album)
        await read()
        return added
    }

    func remove(_ photos: [Photo.ID], from album: Album.ID) async -> Bool {
        guard await library.remove(photos, from: album) else { return false }
        if opened?.id == album { drop(Set(photos)) }
        return true
    }

    /// nil 이면 저절로 정해지는 표지로 돌아간다.
    func chooseCover(_ photo: Photo.ID?, for album: Album.ID) async {
        covers.choose(photo, for: album)
        await read()
    }

    private func finish(_ isDone: Bool) async {
        if isDone { await read() } else { hasFailed = true }
    }
}
