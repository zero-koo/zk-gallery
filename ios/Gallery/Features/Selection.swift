import SwiftUI

/// 되살릴 때 다시 고르는 사진.
struct HeldChoice: Codable, Equatable {
    let photos: Set<Photo.ID>
    var sheet: PhotoSheet?
}

/// 격자에서 여러 장을 골라 한 번에 처리하는 상태. 격자가 무엇을 보이든 같다(docs/adr/0016).
@Observable final class Selection {
    /// 고르는 중이 아니면 nil 이다. 「고르기」로 시작하면 비어 있을 수 있다.
    private(set) var chosen: Set<Photo.ID>?
    let sharing: Sharing
    private(set) var notice: Notice?
    /// 태그의 판이 열려 있는 동안에는 고른 것을 그대로 둔다. 보던 태그를 떼면 사진이 격자에서 빠지고 고르기가 끝나
    /// 판까지 닫혀서, 잘못 뗀 것을 다시 달 수 없다.
    var sheet: PhotoSheet? {
        didSet {
            guard sheet == nil else { return }
            let waiting = afterSheet
            afterSheet = AfterSheet()
            if waiting.untaggable > 0 { tell(.tagImpossible(waiting.untaggable)) }
            if let photos = waiting.photos { update(to: photos) }
        }
    }
    @ObservationIgnored private var afterSheet = AfterSheet()

    /// 태그의 판을 닫은 뒤에 할 일.
    private struct AfterSheet {
        var photos: [Photo]?
        /// 태그를 달 수 없어 빼고 연 장수. 판에 가리지 않게 닫은 뒤에 알린다.
        var untaggable = 0
    }

    @ObservationIgnored private let library: any PhotoLibrary
    private let onDelete: (Set<Photo.ID>) -> Void
    private var photos: [Photo] = []
    private var ids: Set<Photo.ID> = []
    /// 되살린 뒤 목록을 읽으면 다시 여는 판.
    @ObservationIgnored private var reopening: PhotoSheet?
    @ObservationIgnored private var deletion: Deletion?
    /// 몇 번째 고르기인지. 앞의 고르기에서 시킨 일의 답을 가려낸다.
    @ObservationIgnored private var round = 0

    static let mostShared = 500

    private struct Deletion {
        let id = UUID()
        let photos: Set<Photo.ID>
        /// 지울 수 없어 빼고 보낸 장수.
        let left: Int
    }

    init(library: any PhotoLibrary, restored: HeldChoice? = nil, onDelete: @escaping (Set<Photo.ID>) -> Void = { _ in }) {
        chosen = restored?.photos
        reopening = restored?.sheet
        self.library = library
        self.onDelete = onDelete
        sharing = Sharing(library: library)
    }

    var isOn: Bool { chosen != nil }
    /// 고른 것이 모두 즐겨찾기다.
    var isFavorite: Bool {
        guard let chosen, !chosen.isEmpty else { return false }
        return photos.allSatisfy { $0.isFavorite || !chosen.contains($0.id) }
    }

    var held: HeldChoice? { chosen.map { HeldChoice(photos: $0, sheet: sheet ?? reopening) } }

    // MARK: 고르기

    func start() { chosen = [] }

    /// 마지막 한 장을 빼면 끝난다. 끄는 사이에 없어진 사진은 다시 들이지 않는다.
    func choose(_ photos: Set<Photo.ID>) {
        let photos = photos.intersection(ids)
        if photos.isEmpty { end() } else if photos != chosen { chosen = photos }
    }

    func toggle(_ photo: Photo.ID) { choose((chosen ?? []).symmetricDifference([photo])) }

    func end() {
        chosen = nil
        notice = nil
        deletion = nil
        round += 1
        sharing.stop()
        // 화면이 없어져 끝났으면 판을 닫아 줄 화면도 없다.
        sheet = nil
    }

    /// 없어진 사진은 세지도 보내지도 않는다. 고를 사진이 하나도 없으면 끝낸다.
    func update(to photos: [Photo]) {
        self.photos = photos
        // 고른 것을 거르기 전에 연다. 보던 태그를 떼고 앱을 나갔으면 고른 사진이 격자에 없다.
        if reopening?.kind == .tags, isOn {
            sheet = reopening
            reopening = nil
        }
        guard sheet?.kind != .tags else {
            afterSheet.photos = photos
            return
        }
        ids = Set(photos.map(\.id))
        if let chosen, ids.isEmpty || !chosen.isSubset(of: ids) { choose(chosen) }
        if let reopening, isOn { sheet = PhotoSheet(kind: reopening.kind, photos: chosenInOrder) }
        reopening = nil
        // 지웠다는 답이 오지 않아도 모두 없어졌으면 지운 것이다.
        if let deletion, deletion.photos.isDisjoint(with: ids) { finish(deletion) }
    }

    // MARK: 할 일

    /// 태그를 달 수 없는 사진은 빼고 연다.
    func open(_ kind: PhotoSheet.Kind) async {
        guard kind == .tags else {
            sheet = PhotoSheet(kind: kind, photos: chosenInOrder)
            return
        }
        let round = round
        let (able, unable) = await split(\.canTag)
        guard round == self.round, sheet == nil else { return }
        guard !able.isEmpty else { return tell(.tagImpossible(unable)) }
        afterSheet.untaggable = unable
        sheet = PhotoSheet(kind: kind, photos: able)
    }

    func setFavorite(_ isFavorite: Bool) async {
        let round = round
        let (able, unable) = await split(\.canFavorite)
        var isDone = true
        if !able.isEmpty { isDone = await library.setFavorite(isFavorite, of: able) }
        guard round == self.round else { return }
        if !isDone { tell(.favoriteNotChanged) } else if unable > 0 { tell(.favoriteImpossible(unable)) }
    }

    /// 지웠다는 답이나 목록에서 없어지는 것 가운데 먼저 온 것으로 끝낸다.
    func delete() async {
        let round = round
        let (able, unable) = await split(\.canDelete)
        // 두 번 누르면 확인 창이 두 번 뜬다. 답이 오지 않은 채 고른 것이 바뀌었으면 새로 묻는다.
        guard round == self.round, deletion?.photos != Set(able) else { return }
        let deletion = Deletion(photos: Set(able), left: unable)
        guard !able.isEmpty else { return finish(deletion) }
        self.deletion = deletion
        let result = await library.delete(able)
        if case .deleted = result { onDelete(Set(able)) }
        guard self.deletion?.id == deletion.id else { return }
        switch result {
        case .deleted: finish(deletion)
        case .cancelled:
            self.deletion = nil
            tell(.notDeleted)
        case .failed:
            self.deletion = nil
            tell(.deleteFailed)
        }
    }

    private func finish(_ deletion: Deletion) {
        self.deletion = nil
        if let chosen { choose(chosen.subtracting(deletion.photos)) }
        if deletion.left > 0 { tell(.deleteImpossible(deletion.left)) }
    }

    /// 고른 것을 할 수 있는 것과, 할 수 없는 것의 수로 나눈다.
    private func split(_ ability: KeyPath<PhotoAbilities, Bool>) async -> (able: [Photo.ID], unable: Int) {
        let ids = chosenInOrder
        let abilities = await library.abilities(for: ids)
        let able = ids.filter { abilities[$0]?[keyPath: ability] == true }
        return (able, ids.count - able.count)
    }

    var chosenInOrder: [Photo.ID] {
        guard let chosen else { return [] }
        return photos.lazy.map(\.id).filter(chosen.contains)
    }

    /// 빼면 고르기가 끝난다. [remove] 는 뺐는지를 답한다.
    func removeFromAlbum(_ remove: ([Photo.ID]) async -> Bool) async {
        let round = round
        let isDone = await remove(chosenInOrder)
        guard round == self.round else { return }
        if isDone { end() } else { tell(.albumNotChanged) }
    }

    // MARK: 공유

    /// 누른 때에 고른 것을 보낸다. 꺼내는 동안 고른 것이 바뀌어도 그대로다.
    func share() {
        let ids = chosenInOrder
        guard ids.count <= Self.mostShared else { return tell(.tooManyToShare(Self.mostShared)) }
        sharing.start(ids) { [weak self] in self?.tell(.shareFailed) }
    }

    func tell(_ text: LocalizedStringResource) {
        if isOn { notice = Notice(text) }
    }

    func hide(_ notice: Notice) {
        if self.notice == notice { self.notice = nil }
    }
}
