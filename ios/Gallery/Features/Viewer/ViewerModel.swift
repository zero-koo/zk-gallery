import SwiftUI

/// 되살릴 때 다시 여는 전체 화면.
struct HeldViewer: Codable, Equatable {
    let photo: PhotoMark
    var zoom: PhotoZoom?
    var showsInfo = false
    var isAddingToAlbum = false
}

/// 전체 화면 하나가 열려 있는 동안의 상태.
@Observable final class ViewerModel: Identifiable {
    let library: any PhotoLibrary
    /// 이 사진을 연 앨범. 앨범에서 열면 그 앨범의 목록을 따른다.
    let album: Album.ID?
    private(set) var pages: ViewerPages<Photo>
    /// 넘기는 도중이면 두 장의 사이다.
    private(set) var place: CGFloat
    var loading = PhotoLoading.ready
    let sharing: Sharing
    private(set) var notice: Notice?
    var showsInfo: Bool
    /// 앨범에 넣는 판에 넘긴 사진.
    var adding: PhotosToAdd?
    private(set) var abilities = PhotoAbilities()
    private let onDelete: (Set<Photo.ID>) -> Void
    /// 하나뿐이던 사진을 지웠다.
    var isEmpty: Bool { pages.pages.isEmpty }

    @ObservationIgnored weak var pager: PhotoPagerView<Photo>?
    @ObservationIgnored let restoredZoom: PhotoZoom?
    @ObservationIgnored private var photos: [Photo]
    /// 이 안에서만 넘어간다. nil 이면 모든 사진이다.
    private let only: Set<Photo.ID>?
    @ObservationIgnored private var deleting: Set<Photo.ID> = []
    @ObservationIgnored private var deleted: Set<Photo.ID> = []
    /// 라이브러리가 바뀌었다고 알리기 전에 보일 별.
    private var favorites: [Photo.ID: Bool] = [:]

    init(
        photos: [Photo], opened: Photo.ID, library: any PhotoLibrary, stayingInside: Bool = false, album: Album.ID? = nil,
        restored: HeldViewer? = nil, onDelete: @escaping (Set<Photo.ID>) -> Void = { _ in }
    ) {
        self.onDelete = onDelete
        self.album = album
        restoredZoom = restored?.zoom
        showsInfo = restored?.showsInfo == true
        adding = restored?.isAddingToAlbum == true ? PhotosToAdd(photos: [opened]) : nil
        self.photos = photos
        only = stayingInside ? Set(photos.map(\.id)) : nil
        self.library = library
        sharing = Sharing(library: library)
        let pages = ViewerPages(photos, current: opened)
        self.pages = pages
        place = CGFloat(pages.current)
    }

    var seen: Photo? { pages.seen?.photo }
    var seenID: Photo.ID? { pages.seen?.id }
    var isFavorite: Bool { seen.map { favorites[$0.id] ?? $0.isFavorite } ?? false }

    /// 다른 곳에서 지워 빈 장을 보고 있으면 되살릴 것이 없다.
    var held: HeldViewer? {
        seen.map {
            HeldViewer(photo: PhotoMark($0), zoom: pager?.looking ?? restoredZoom, showsInfo: showsInfo, isAddingToAlbum: adding != nil)
        }
    }

    // MARK: 넘기기

    func move(to place: CGFloat) {
        let place = min(max(place, 0), CGFloat(max(pages.pages.count - 1, 0)))
        if self.place != place { self.place = place }
        let page = Int(place.rounded())
        guard page != pages.current else { return }
        pages.turn(to: page)
        seenChanged()
    }

    private func seenChanged() {
        abilities = PhotoAbilities()
        sharing.stop()
    }

    func readAbilities() async {
        guard let id = seenID else { return }
        let abilities = await library.abilities(for: [id])[id] ?? PhotoAbilities()
        if id == seenID { self.abilities = abilities }
    }

    func update(to photos: [Photo]) {
        let photos = only.map { only in photos.filter { only.contains($0.id) } } ?? photos
        self.photos = photos
        favorites = [:]
        let ids = Set(photos.map(\.id))
        let gone = deleting.subtracting(ids)
        deleting.subtract(gone)
        deleted.formUnion(gone)
        showPhotos()
        // 목록에서도 없어졌으면 더 가릴 것이 없다. 사진 앱에서 되돌리면 다시 보여야 한다.
        deleted.formIntersection(ids)
    }

    private func showPhotos() {
        let seen = seenID
        pages = pages.updated(to: photos, deleted: deleted)
        place = CGFloat(pages.current)
        if seenID != seen { seenChanged() }
    }

    // MARK: 할 일

    func setFavorite(_ isFavorite: Bool) async {
        guard let id = seenID else { return }
        favorites[id] = isFavorite
        if await !library.setFavorite(isFavorite, of: [id]) {
            favorites[id] = nil
            tell(.favoriteNotChanged)
        }
    }

    /// 지웠다는 답이나 목록에서 없어지는 것 가운데 먼저 온 것으로 끝낸다.
    func delete() async {
        guard let id = seenID, deleting.insert(id).inserted else { return }
        let result = await library.delete([id])
        if case .deleted = result { onDelete([id]) }
        guard deleting.remove(id) != nil else { return }
        switch result {
        case .deleted:
            deleted.insert(id)
            showPhotos()
        case .cancelled: tell(.notDeleted)
        case .failed: tell(.deleteFailed)
        }
    }

    /// 빼면 다음 사진으로 넘어간다. 마지막 사진이면 닫힌다.
    func removeFromAlbum(_ remove: ([Photo.ID]) async -> Bool) async {
        guard let id = seenID, deleting.insert(id).inserted else { return }
        let isDone = await remove([id])
        guard deleting.remove(id) != nil else { return }
        if isDone {
            deleted.insert(id)
            showPhotos()
        } else {
            tell(.albumNotChanged)
        }
    }

    func tell(_ text: LocalizedStringResource) { notice = Notice(text) }

    func share() {
        guard let id = seenID else { return }
        sharing.start([id]) { [weak self] in self?.tell(.shareFailed) }
    }

    func hide(_ notice: Notice) {
        if self.notice == notice { self.notice = nil }
    }
}
