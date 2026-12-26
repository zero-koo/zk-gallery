import SwiftUI

struct RootView: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    @State private var store: PhotoStore
    @State private var albums: AlbumStore
    @State private var menu = MenuState()
    @State private var menuHeight: CGFloat = 0
    @State private var map = MapModel()
    @State private var viewer: ViewerModel?
    /// 전체 화면이 커져 나온 칸이 든 곳.
    @State private var viewerSpace: Namespace.ID?
    @State private var selection: Selection
    @Namespace private var cellSpace
    @Namespace private var daySpace
    @Namespace private var panelSpace
    @Namespace private var placeSpace
    @Namespace private var albumSpace
    @Namespace private var coverSpace
    @Namespace private var favoritesSpace
    @Environment(Settings.self) private var settings
    @Environment(\.colorScheme) private var theme

    init(library: any PhotoLibrary, isPartial: Bool) {
        self.library = library
        self.isPartial = isPartial
        let store = PhotoStore()
        _store = State(initialValue: store)
        let albums = AlbumStore(library: library)
        _albums = State(initialValue: albums)
        _selection = State(
            initialValue: Selection(library: library) { Self.drop($0, from: store, albums) })
    }

    var body: some View {
        GeometryReader { window in
            let isPanelOpen = menu.tab == .map && menu.pages.isEmpty && map.selected != nil
            let isBeside = MapPanel.isBeside(
                windowWidth: window.size.width + window.safeAreaInsets.leading + window.safeAreaInsets.trailing)
            ZStack(alignment: .bottom) {
                tabs
                    // 안전 영역에 더하면 TabView 안의 목록까지 전해지지 않는다. 목록은 홈 표시줄의 자리를 스스로 비운다.
                    .contentMargins(.bottom, max(0, menuHeight + GlassMenu.gapAbove - window.safeAreaInsets.bottom), for: .scrollContent)
                if selection.isOn {
                    SelectionActions(selection: selection, library: library)
                } else if !isPanelOpen || isBeside {
                    // 좁은 창에서는 지도의 판이 메뉴를 대신한다.
                    GlassMenu(state: $menu, favorites: store.favorites?.photos.count, sidePanel: isPanelOpen ? MapPanel.sideWidth : 0)
                        .onGeometryChange(for: CGFloat.self) {
                            $0.size.height
                        } action: {
                            menuHeight = $0
                        }
                        .transition(.opacity)
                }
            }
            .animation(.default, value: selection.isOn)
            .animation(.smooth(duration: 0.3), value: isPanelOpen)
            // 메뉴는 시스템의 탭 막대처럼 홈 표시줄의 자리까지 내려간다.
            .ignoresSafeArea(.container, edges: .bottom)
        }
        .task { await store.follow(library) }
        .task(id: PlacesWanted(isOn: settings.values.readsPlaces, isSeen: menu.tab == .map || map.clusters != nil, photos: store.photos)) {
            if !settings.values.readsPlaces {
                map.forget()
            } else if menu.tab == .map || map.clusters != nil, let photos = store.photos {
                await map.read(photos, from: library)
            }
        }
        .task { await albums.follow() }
        .onChange(of: menu.openedAlbum) { if let id = menu.openedAlbum { Task { await albums.open(id) } } }
        // 목록마다 따로 읽는다. 아직 읽지 않은 목록으로 고치면 방금 바꾼 별이 잠깐 되돌아간다.
        .onChange(of: store.photos) {
            if let photos = store.photos, let viewer, viewer.album == nil { viewer.update(to: photos.photos) }
        }
        .onChange(of: albums.opened) {
            guard let opened = albums.opened, let viewer, viewer.album == opened.id else { return }
            if opened.isGone { viewer.update(to: []) } else if let photos = opened.photos { viewer.update(to: photos.photos) }
        }
        .onChange(of: selectable) { if let selectable { selection.update(to: selectable.photos) } }
        // 고르는 동안에는 격자가 없어질 때만 화면이 바뀐다. 닫기와 메뉴가 없는 화면에 갇히지 않게 고르기도 끝낸다.
        .onChange(of: menu.pages) { if selection.isOn { selection.end() } }
        .fullScreenCover(item: $viewer) { viewer in
            ViewerScreen(model: viewer, cellSpace: viewerSpace ?? cellSpace, theme: theme)
                #if DEBUG
                    .modifier(FakeCapture())
                #endif
        }
        .alert(
            Text(.albumNotChanged), isPresented: Binding(get: { albums.hasFailed }, set: { if !$0 { albums.hasFailed = false } })
        ) {}
        .environment(albums)
    }

    /// 탭 막대는 감추고 자리마다 보던 상태를 지키는 데만 쓴다. 메뉴는 막대로 만들 수 없다(docs/specs/ios-v1.md 의 메뉴와 테마).
    private var tabs: some View {
        TabView(selection: .constant(menu.tab)) {
            ForEach(MenuTab.allCases, id: \.self) { tab in
                Tab(value: tab) {
                    NavigationStack(path: pages(on: tab)) {
                        screen(for: tab)
                            .navigationDestination(for: Page.self) { screen(for: $0) }
                    }
                    .toolbarVisibility(.hidden, for: .tabBar)
                }
            }
        }
    }

    @ViewBuilder private func screen(for tab: MenuTab) -> some View {
        switch tab {
        case .photos:
            PhotosScreen(
                photos: store.photos, library: library, isPartial: isPartial, selection: selection, opened: seen(in: cellSpace),
                cellSpace: cellSpace
            ) { open($0, among: store.photos, stayingInside: false, from: cellSpace) }
        case .calendar:
            // 넘어가는 도중에 다른 날을 눌러도 하루만 열린다.
            CalendarScreen(calendar: store.calendar, library: library) { menu.pages = [.day($0)] }
        case .map:
            MapScreen(
                model: map, library: library, menuRoom: menuHeight + GlassMenu.gapAbove, opened: seen(in: panelSpace),
                cellSpace: panelSpace,
                links: .init(onOpen: { open($0, in: $1, from: panelSpace) }, onShowAll: { menu.pages = [.place($0)] })
            )
        case .albums: AlbumsScreen(library: library, isPartial: isPartial) { menu[.albums] = [.album($0)] }
        }
    }

    @ViewBuilder private func screen(for page: Page) -> some View {
        switch page {
        case .day(let day):
            DayScreen(
                day: day, calendar: store.calendar, library: library, selection: selection, opened: seen(in: daySpace),
                cellSpace: daySpace
            ) {
                // 뒤로 가기와 함께 누르면 닫히고 있는 격자도 누름을 받는다.
                if menu.pages.contains(page) { open($0, among: store.calendar?.photos(on: day), from: daySpace) }
            }
        case .album(let id):
            AlbumScreen(
                id: id, library: library, selection: selection, opened: seen(in: albumSpace), cellSpace: albumSpace,
                onOpen: {
                    if menu.pages.contains(page) { open($0, among: photos(inAlbum: id), album: id, from: albumSpace) }
                },
                onPickCover: { menu.pages = [page, .cover(id)] },
                onShowPhotos: { menu.go(to: .photos) }
            )
        case .cover(let id): CoverScreen(id: id, library: library, cellSpace: coverSpace)
        case .more(.favorites):
            FavoritesScreen(
                photos: store.favorites, library: library, selection: selection, opened: seen(in: favoritesSpace),
                cellSpace: favoritesSpace
            ) {
                // 별을 풀어도 닫을 때까지 남아, 잘못 풀었을 때 다시 줄 수 있다.
                if menu.pages.contains(page) { open($0, among: store.favorites, from: favoritesSpace) }
            }
        case .more(.trash): TrashScreen()
        case .more(.settings): SettingsScreen()
        case .more(.about): AboutScreen()
        case .crashLog: CrashLogScreen()
        case .privacy: PrivacyScreen()
        case .licenses: LicenseScreen()
        case .place(let place):
            PlaceScreen(
                place: place, clusters: map.clusters, library: library, selection: selection, opened: seen(in: placeSpace),
                cellSpace: placeSpace,
                // 그날의 격자와 같은 까닭이다.
                onOpen: { if menu.pages.contains(page) { open($0, in: $1, from: placeSpace) } }
            )
        }
    }

    /// 그 화면에서 연 전체 화면으로 보고 있는 사진.
    private func seen(in space: Namespace.ID) -> Photo.ID? { viewerSpace == space ? viewer?.seenID : nil }

    private func open(_ photo: Photo.ID, in place: FoundCluster, from space: Namespace.ID) {
        open(photo, among: place.photos, from: space)
    }

    private func open(
        _ photo: Photo.ID, among photos: PhotosByDay?, stayingInside: Bool = true, album: Album.ID? = nil, from space: Namespace.ID
    ) {
        if let photos { open(photo, among: photos.photos, stayingInside: stayingInside, album: album, from: space) }
    }

    /// 일부만 여는 격자에서 열면 그 안에서만 넘어간다.
    private func open(
        _ photo: Photo.ID, among photos: [Photo], stayingInside: Bool = true, album: Album.ID? = nil, from space: Namespace.ID
    ) {
        viewerSpace = space
        viewer = ViewerModel(photos: photos, opened: photo, library: library, stayingInside: stayingInside, album: album) {
            Self.drop($0, from: store, albums)
        }
    }

    private func pages(on tab: MenuTab) -> Binding<[Page]> {
        Binding(get: { menu[tab] }, set: { menu[tab] = $0 })
    }

    /// 고를 수 있는 사진. 보고 있는 격자의 것뿐이다. 공유 앨범의 사진은 그 앨범에만 있다.
    private var selectable: PhotosByDay? {
        switch menu.pages.last {
        case .day(let day): store.calendar?.photos(on: day)
        case .album(let id): photos(inAlbum: id)
        case .more(.favorites): store.favorites
        default: store.photos
        }
    }

    private func photos(inAlbum id: Album.ID) -> PhotosByDay? { albums.opened?.id == id ? albums.opened?.photos : nil }

    /// 지운 사진을 다시 읽기를 기다리지 않고 모든 목록에서 뺀다.
    private static func drop(_ photos: Set<Photo.ID>, from store: PhotoStore, _ albums: AlbumStore) {
        store.remove(photos)
        albums.drop(photos)
    }
}

/// 찍은 곳을 다시 읽어야 할 때 바뀌는 값. 지도를 열기 전에는 읽지 않는다.
private struct PlacesWanted: Equatable {
    let isOn: Bool
    let isSeen: Bool
    let photos: PhotosByDay?
}
