import SwiftUI

struct RootView: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    @State private var store = PhotoStore()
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
    @Environment(Settings.self) private var settings
    @Environment(\.colorScheme) private var theme

    init(library: any PhotoLibrary, isPartial: Bool) {
        self.library = library
        self.isPartial = isPartial
        _selection = State(initialValue: Selection(library: library))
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
                    SelectionActions(selection: selection)
                } else if !isPanelOpen || isBeside {
                    // 좁은 창에서는 지도의 판이 메뉴를 대신한다.
                    GlassMenu(state: $menu, sidePanel: isPanelOpen ? MapPanel.sideWidth : 0)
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
        .onChange(of: store.photos) {
            if let photos = store.photos { viewer?.update(to: photos.photos) }
        }
        .onChange(of: selectable) { if let selectable { selection.update(to: selectable.photos) } }
        .fullScreenCover(item: $viewer) { viewer in
            ViewerScreen(model: viewer, cellSpace: viewerSpace ?? cellSpace, theme: theme)
                #if DEBUG
                    .modifier(FakeCapture())
                #endif
        }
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
            ) { opened in
                open(ViewerModel(photos: store.photos?.photos ?? [], opened: opened, library: library), from: cellSpace)
            }
        case .calendar:
            // 넘어가는 도중에 다른 날을 눌러도 하루만 열린다.
            CalendarScreen(calendar: store.calendar, library: library) { menu.pages = [.day($0)] }
        case .map:
            MapScreen(
                model: map, library: library, menuRoom: menuHeight + GlassMenu.gapAbove, opened: seen(in: panelSpace),
                cellSpace: panelSpace,
                links: .init(onOpen: { open($0, in: $1, from: panelSpace) }, onShowAll: { menu.pages = [.place($0)] })
            )
        case .albums: AlbumsScreen()
        }
    }

    @ViewBuilder private func screen(for page: Page) -> some View {
        switch page {
        case .day(let day):
            DayScreen(
                day: day, calendar: store.calendar, library: library, selection: selection, opened: seen(in: daySpace),
                cellSpace: daySpace
            ) { opened in
                // 뒤로 가기와 함께 누르면 닫히고 있는 격자도 누름을 받는다.
                guard menu.pages.contains(page), let photos = store.calendar?.photos(on: day) else { return }
                open(ViewerModel(photos: photos.photos, opened: opened, library: library, stayingInside: true), from: daySpace)
            }
        case .more(.favorites): FavoritesScreen()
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

    /// 묶음에서 열면 그 안에서만 넘어간다.
    private func open(_ photo: Photo.ID, in place: FoundCluster, from space: Namespace.ID) {
        open(ViewerModel(photos: place.photos, opened: photo, library: library, stayingInside: true), from: space)
    }

    private func open(_ viewer: ViewerModel, from space: Namespace.ID) {
        viewerSpace = space
        self.viewer = viewer
    }

    private func pages(on tab: MenuTab) -> Binding<[Page]> {
        Binding(get: { menu[tab] }, set: { menu[tab] = $0 })
    }

    /// 고를 수 있는 사진. 그날의 격자에서는 그날의 것뿐이다.
    private var selectable: PhotosByDay? {
        if case .day(let day) = menu.pages.last { store.calendar?.photos(on: day) } else { store.photos }
    }
}

/// 찍은 곳을 다시 읽어야 할 때 바뀌는 값. 지도를 열기 전에는 읽지 않는다.
private struct PlacesWanted: Equatable {
    let isOn: Bool
    let isSeen: Bool
    let photos: PhotosByDay?
}
