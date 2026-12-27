import Foundation

/// 메뉴에서 바로 가는 자리.
enum MenuTab: String, Codable, CaseIterable {
    case photos, calendar, map, albums

    var name: LocalizedStringResource {
        switch self {
        case .photos: .photos
        case .calendar: .calendar
        case .map: .map
        case .albums: .albums
        }
    }

    var symbol: String {
        switch self {
        case .photos: "photo"
        case .calendar: "calendar"
        case .map: "map"
        case .albums: "rectangle.stack"
        }
    }
}

/// 더보기에서 여는 화면.
enum MoreItem: String, Codable, CaseIterable {
    case favorites, trash, settings, about

    var name: LocalizedStringResource {
        switch self {
        case .favorites: .favorites
        case .trash: .trash
        case .settings: .settings
        case .about: .about
        }
    }

    var symbol: String {
        switch self {
        case .favorites: "star"
        case .trash: "trash"
        case .settings: "gearshape"
        case .about: "info.circle"
        }
    }
}

/// 메뉴의 자리 위에 쌓이는 화면.
enum Page: Codable, Hashable {
    /// 달력에서 누른 날의 격자.
    case day(Day)
    case album(Album.ID)
    /// 앨범의 표지를 고르는 격자.
    case cover(Album.ID)
    case tag(Tag.ID)
    case more(MoreItem)
    case crashLog, privacy, licenses
    /// 지도에서 고른 묶음의 격자.
    case place(PlaceKey)
}

/// 지금 보고 있는 곳. 자리마다 보던 화면을 남긴다. 더보기의 화면은 그것을 연 자리 위에 놓이고, 자리를 고르면 닫힌다.
struct MenuState: Codable, Equatable {
    private(set) var tab = MenuTab.photos
    private var pagesOnTabs: [MenuTab: [Page]] = [:]

    /// [tab] 위에 쌓인 화면.
    var pages: [Page] {
        get { self[tab] }
        set { self[tab] = newValue }
    }

    subscript(tab: MenuTab) -> [Page] {
        get { pagesOnTabs[tab] ?? [] }
        set { pagesOnTabs[tab] = newValue }
    }

    /// 자리마다 쌓인 모든 화면.
    var allPages: [Page] { pagesOnTabs.values.flatMap { $0 } }

    /// 더보기에서 연 화면. 그 안쪽의 화면에 있을 때 다시 열면 첫 화면으로 돌아온다.
    var more: MoreItem? {
        get {
            pages.lazy.compactMap { if case .more(let item) = $0 { item } else { nil } }.first
        }
        set {
            let below = pages.prefix { if case .more = $0 { false } else { true } }
            pages = below + (newValue.map { [.more($0)] } ?? [])
        }
    }

    var openedAlbum: Album.ID? {
        self[.albums].lazy.compactMap { if case .album(let id) = $0 { id } else { nil } }.first
    }

    var openedTag: Tag.ID? {
        self[.albums].lazy.compactMap { if case .tag(let id) = $0 { id } else { nil } }.first
    }

    /// 메뉴에서 고른 것으로 보일 자리. 더보기의 화면에 있는 동안은 없다.
    var selectedTab: MenuTab? { more == nil ? tab : nil }

    /// 고른 자리를 다시 누르면 그 자리의 첫 화면으로 간다.
    mutating func go(to tab: MenuTab) {
        if selectedTab == tab { pages = [] }
        more = nil
        self.tab = tab
    }
}
