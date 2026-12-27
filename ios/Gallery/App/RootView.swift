import SwiftUI

struct RootView: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    let places: SeenPlacesFile
    @State private var store: PhotoStore
    @State private var albums: AlbumStore
    @State private var tags = TagStore()
    @State private var menu: MenuState
    @State private var menuHeight: CGFloat = 0
    @State private var map: MapModel
    @State private var viewer: ViewerModel?
    /// 전체 화면이 커져 나온 칸이 든 곳.
    @State private var viewerSpace: Namespace.ID?
    @State private var selection: Selection
    @State private var kept: KeptPlaces
    /// 되살린 뒤 그 격자의 사진을 읽으면 다시 열 전체 화면.
    @State private var reopening: HeldViewer?
    @Namespace private var cellSpace
    @Namespace private var daySpace
    @Namespace private var panelSpace
    @Namespace private var placeSpace
    @Namespace private var albumSpace
    @Namespace private var coverSpace
    @Namespace private var favoritesSpace
    @Namespace private var tagSpace
    @Environment(Settings.self) private var settings
    @Environment(\.colorScheme) private var theme
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.appearsActive) private var appearsActive

    init(library: any PhotoLibrary, isPartial: Bool, places: SeenPlacesFile) {
        self.library = library
        self.isPartial = isPartial
        self.places = places
        let seen = places.last
        _menu = State(initialValue: seen.menu)
        _map = State(initialValue: MapModel(restored: seen.map))
        _kept = State(initialValue: KeptPlaces(restored: seen))
        _reopening = State(initialValue: seen.viewer)
        let store = PhotoStore()
        _store = State(initialValue: store)
        let albums = AlbumStore(library: library)
        _albums = State(initialValue: albums)
        _selection = State(
            initialValue: Selection(library: library, restored: seen.chosen) { Self.drop($0, from: store, albums) })
    }

    var body: some View {
        GeometryReader { window in
            let isPanelOpen = menu.tab == .map && menu.pages.isEmpty && map.selected != nil
            let isBeside = MapPanel.isBeside(
                windowWidth: window.size.width + window.safeAreaInsets.leading + window.safeAreaInsets.trailing)
            ZStack(alignment: .bottom) {
                tabs
                    .environment(\.statusHeight, window.safeAreaInsets.top)
                    // 안전 영역에 더하면 TabView 안의 목록까지 전해지지 않는다. 목록은 홈 표시줄의 자리를 스스로 비운다.
                    .contentMargins(.bottom, max(0, menuHeight + GlassMenu.gapAbove - window.safeAreaInsets.bottom), for: .scrollContent)
                Group {
                    if selection.isOn {
                        SelectionActions(selection: selection, library: library)
                    } else if !isPanelOpen || isBeside {
                        // 좁은 창에서는 지도의 판이 메뉴를 대신한다.
                        GlassMenu(
                            state: Binding(get: { menu }, set: { if viewer == nil { menu = $0 } }),
                            favorites: store.favorites?.photos.count, sidePanel: isPanelOpen ? MapPanel.sideWidth : 0
                        )
                        .onGeometryChange(for: CGFloat.self) {
                            $0.size.height
                        } action: {
                            menuHeight = $0
                        }
                        .transition(.opacity)
                    }
                }
                .frame(maxHeight: .infinity, alignment: .bottom)
                // 태그를 찾을 때 키보드 위로 따라 올라와 목록을 가리지 않는다.
                .ignoresSafeArea(.keyboard)
            }
            .animation(.default, value: selection.isOn)
            .animation(.smooth(duration: 0.3), value: isPanelOpen)
            // 메뉴는 시스템의 탭 막대처럼 홈 표시줄의 자리까지 내려간다.
            .ignoresSafeArea(.container, edges: .bottom)
        }
        .readsWindowWidth()
        // 되살리다가 꺼지면 다음에는 처음 자리에서 시작하게 지운다. 읽을 때 지우면 iOS 가 화면 없이 미리 띄웠다 끝낼 때 잃는다.
        .onAppear(perform: places.forget)
        // 뒤로 간 뒤에는 iOS 가 알리지 않고 끝낸다. 옆에 띄운 설정에서 권한을 바꾸면 뒤로 가지 않고도 끝난다.
        .onChange(of: scenePhase == .background || !appearsActive) { $1 ? places.save(seen) : places.forget() }
        .onChange(of: menu) { reopening = nil }
        .onChange(of: reopening != nil && shelf(on: menu.pages.last) != nil, initial: true) { if $1 { reopen() } }
        .task { await store.follow(library) }
        .task(id: PlacesWanted(isOn: settings.values.readsPlaces, isSeen: menu.tab == .map || map.clusters != nil, photos: store.photos)) {
            if !settings.values.readsPlaces {
                map.forget()
            } else if menu.tab == .map || map.clusters != nil, let photos = store.photos {
                await map.read(photos, from: library)
            }
        }
        .task { await albums.follow() }
        .onChange(of: menu.openedAlbum, initial: true) { if let id = menu.openedAlbum { Task { await albums.open(id) } } }
        .task { await tags.read() }
        .task(id: TagWanted(id: menu.openedTag, book: tags.book, photos: store.photos)) {
            if let id = menu.openedTag, let photos = store.photos { await tags.open(id, in: photos) }
        }
        // 목록마다 따로 읽는다. 아직 읽지 않은 목록으로 고치면 방금 바꾼 별이 잠깐 되돌아간다.
        .onChange(of: store.photos) {
            if let photos = store.photos, let viewer, viewer.album == nil { viewer.update(to: photos.photos) }
        }
        .onChange(of: albums.opened) {
            guard let opened = albums.opened, let viewer, viewer.album == opened.id else { return }
            if opened.isGone { viewer.update(to: []) } else if let photos = opened.photos { viewer.update(to: photos.photos) }
        }
        #if DEBUG || MEASURES
            .task { await measure() }
        #endif
        // 사진을 누르고 전체 화면이 그려지기 전에 이어 누른 것은 뒤의 화면이 받는다. 그때는 고르기, 메뉴, 다른 사진을 모두 듣지 않는다.
        .onChange(of: selection.isOn) { if viewer != nil { selection.end() } }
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
        .environment(tags)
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
                cellSpace: cellSpace, keptPlace: kept.photos
            ) { open($0, from: shelf(on: nil)) }
        case .calendar:
            // 넘어가는 도중에 다른 날을 눌러도 하루만 열린다.
            CalendarScreen(calendar: store.calendar, library: library, keptPlace: kept.calendar) { menu.pages = [.day($0)] }
        case .map:
            MapScreen(
                model: map, library: library, menuRoom: menuHeight + GlassMenu.gapAbove, opened: seen(in: panelSpace),
                cellSpace: panelSpace,
                links: .init(
                    onOpen: { open($0, from: Shelf(photos: $1.photos, space: panelSpace)) }, onShowAll: { menu.pages = [.place($0)] })
            )
        case .albums:
            AlbumsScreen(
                photos: store.photos, library: library, isPartial: isPartial, keptPlace: kept.albums,
                onOpenAlbum: { menu[.albums] = [.album($0)] }, onOpenTag: { menu[.albums] = [.tag($0)] })
        }
    }

    @ViewBuilder private func screen(for page: Page) -> some View {
        switch page {
        case .day(let day):
            DayScreen(
                day: day, calendar: store.calendar, library: library, selection: selection, opened: seen(in: daySpace),
                cellSpace: daySpace, keptPlace: kept.grid(on: page)
            ) {
                // 메뉴로 떠나는 격자도 누름을 받는다. 뒤로 가기는 PhotoGrid 가 막는다.
                if menu.pages.contains(page) { open($0, from: shelf(on: page)) }
            }
        case .album(let id):
            AlbumScreen(
                id: id, library: library, selection: selection, opened: seen(in: albumSpace), cellSpace: albumSpace,
                keptPlace: kept.grid(on: page),
                onOpen: { if menu.pages.contains(page) { open($0, from: shelf(on: page)) } },
                onPickCover: { menu.pages = [page, .cover(id)] },
                onShowPhotos: { menu.go(to: .photos) }
            )
        case .cover(let id): CoverScreen(id: id, library: library, cellSpace: coverSpace, keptPlace: kept.grid(on: page))
        case .tag(let id):
            TagScreen(
                id: id, library: library, selection: selection, opened: seen(in: tagSpace), cellSpace: tagSpace,
                keptPlace: kept.grid(on: page)
            ) {
                // 태그를 떼도 즐겨찾기를 풀 때처럼 닫을 때까지 남는다.
                if menu.pages.contains(page) { open($0, from: shelf(on: page)) }
            }
        case .more(.favorites):
            FavoritesScreen(
                photos: store.favorites, library: library, selection: selection, opened: seen(in: favoritesSpace),
                cellSpace: favoritesSpace, keptPlace: kept.grid(on: page)
            ) {
                // 별을 풀어도 닫을 때까지 남아, 잘못 풀었을 때 다시 줄 수 있다.
                if menu.pages.contains(page) { open($0, from: shelf(on: page)) }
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
                cellSpace: placeSpace, keptPlace: kept.grid(on: page),
                // 그날의 격자와 같은 까닭이다.
                onOpen: { if menu.pages.contains(page) { open($0, from: Shelf(photos: $1.photos, space: placeSpace)) } }
            )
        }
    }

    /// 그 화면에서 연 전체 화면으로 보고 있는 사진.
    private func seen(in space: Namespace.ID) -> Photo.ID? { viewerSpace == space ? viewer?.seenID : nil }

    /// 격자에서 연 전체 화면이 넘겨 볼 사진.
    private struct Shelf {
        let photos: [Photo]
        let space: Namespace.ID
        /// 일부만 여는 격자에서 열면 그 안에서만 넘어간다.
        var stayingInside = true
        var album: Album.ID?
    }

    /// 그 화면의 격자. nil 이면 자리의 첫 화면이다. 아직 읽지 못했거나 격자가 없으면 nil 이다.
    private func shelf(on page: Page?) -> Shelf? {
        switch page {
        case nil where menu.tab == .photos: store.photos.map { Shelf(photos: $0.photos, space: cellSpace, stayingInside: false) }
        case nil where menu.tab == .map: map.selected.map { Shelf(photos: $0.photos, space: panelSpace) }
        case .day(let day): store.calendar.map { Shelf(photos: $0.photos(on: day).photos, space: daySpace) }
        case .album(let id): photos(inAlbum: id).map { Shelf(photos: $0.photos, space: albumSpace, album: id) }
        case .tag(let id): tags.photos(with: id).map { Shelf(photos: $0.photos, space: tagSpace) }
        case .more(.favorites): store.favorites.map { Shelf(photos: $0.photos, space: favoritesSpace) }
        case .place(let place):
            map.clusters.map { Shelf(photos: $0.photos(with: place.photo, level: place.level), space: placeSpace) }
        default: nil
        }
    }

    #if DEBUG || MEASURES
        private func measure() async {
            await Measure.run(
                .init(show: { menu.go(to: $0) }) {
                    if let shelf = shelf(on: nil), let first = shelf.photos.first { open(first.id, from: shelf) }
                })
        }
    #endif

    private func open(_ photo: Photo.ID, from shelf: Shelf?, restored: HeldViewer? = nil) {
        guard let shelf, viewer == nil else { return }
        viewerSpace = shelf.space
        viewer = ViewerModel(
            photos: shelf.photos, opened: photo, library: library, stayingInside: shelf.stayingInside, album: shelf.album,
            restored: restored
        ) {
            Self.drop($0, from: store, albums)
        }
    }

    // MARK: 되살리기

    private var seen: SeenPlaces {
        SeenPlaces(
            menu: menu, photos: kept.photos.held, calendar: kept.calendar.held, albums: kept.albums.held,
            pages: kept.places(on: menu.allPages), map: map.held, viewer: viewer?.held ?? reopening, chosen: selection.held)
    }

    /// 보던 사진이 없어졌으면 가까운 사진을 처음 크기로 연다.
    private func reopen() {
        guard let held = reopening, let shelf = shelf(on: menu.pages.last) else { return }
        reopening = nil
        guard let place = shelf.photos.place(nearest: held.photo) else { return }
        let photo = shelf.photos[place].id
        var now = Transaction()
        now.disablesAnimations = true
        withTransaction(now) { open(photo, from: shelf, restored: photo == held.photo.id ? held : nil) }
    }

    private func pages(on tab: MenuTab) -> Binding<[Page]> {
        Binding(get: { menu[tab] }, set: { menu[tab] = $0 })
    }

    /// 고를 수 있는 사진. 보고 있는 격자의 것뿐이다. 공유 앨범의 사진은 그 앨범에만 있다.
    private var selectable: PhotosByDay? {
        switch menu.pages.last {
        case .day(let day): store.calendar?.photos(on: day)
        case .album(let id): photos(inAlbum: id)
        case .tag(let id): tags.photos(with: id)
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

/// 연 태그의 사진을 다시 골라야 할 때 바뀌는 값.
private struct TagWanted: Equatable {
    let id: Tag.ID?
    let book: TagBook?
    let photos: PhotosByDay?
}

/// 찍은 곳을 다시 읽어야 할 때 바뀌는 값. 지도를 열기 전에는 읽지 않는다.
private struct PlacesWanted: Equatable {
    let isOn: Bool
    let isSeen: Bool
    let photos: PhotosByDay?
}
