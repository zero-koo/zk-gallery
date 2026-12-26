/// 넘겨 보는 한 장. [photo] 가 nil 이면 보는 중에 없어진 사진이다.
nonisolated struct ViewerPage<Viewed: ViewedPhoto>: Equatable {
    let id: Viewed.ID
    let photo: Viewed?
}

/// 들어온 격자의 순서로 놓은 장과 보고 있는 장의 자리.
nonisolated struct ViewerPages<Viewed: ViewedPhoto>: Equatable {
    private(set) var pages: [ViewerPage<Viewed>]
    private(set) var current: Int

    init(_ photos: [Viewed], current: Viewed.ID) {
        pages = photos.map { ViewerPage(id: $0.id, photo: $0) }
        self.current = photos.firstIndex { $0.id == current } ?? 0
    }

    var seen: ViewerPage<Viewed>? { pages.indices.contains(current) ? pages[current] : nil }

    mutating func turn(to page: Int) {
        current = page
    }

    /// 새로 읽은 목록으로 바꾸되 보던 장에 머문다. 여기서 지운([deleted]) 사진이면 그다음 장으로, 맨 끝이었으면 앞 장으로 간다.
    /// 다른 곳에서 지운 사진은 그 자리에 빈 장을 둔다. 말없이 옆 사진으로 넘어가면 다른 사진을 지우거나 보낼 수 있다.
    func updated(to photos: [Viewed], deleted: Set<Viewed.ID>) -> ViewerPages {
        var new = ViewerPages(photos.filter { !deleted.contains($0.id) }, current: "")
        guard let seen else { return new }
        let places = Dictionary(uniqueKeysWithValues: new.pages.enumerated().map { ($1.id, $0) })
        if let same = places[seen.id] {
            new.current = same
            return new
        }
        let next = pages[current...].lazy.compactMap { places[$0.id] }.first
        let before = pages[..<current].reversed().lazy.compactMap { places[$0.id] }.first
        let isMine = deleted.contains(seen.id)
        new.current = next ?? before.map { isMine ? $0 : $0 + 1 } ?? 0
        if !isMine { new.pages.insert(ViewerPage(id: seen.id, photo: nil), at: new.current) }
        return new
    }
}
