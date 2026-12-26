import SwiftUI

struct RootView: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    @State private var store = PhotoStore()
    @State private var menu = MenuState()
    @State private var menuHeight: CGFloat = 0
    @State private var viewer: ViewerModel?
    @State private var selection: Selection
    @Namespace private var cellSpace
    @Environment(\.colorScheme) private var theme

    init(library: any PhotoLibrary, isPartial: Bool) {
        self.library = library
        self.isPartial = isPartial
        _selection = State(initialValue: Selection(library: library))
    }

    var body: some View {
        GeometryReader { window in
            ZStack(alignment: .bottom) {
                tabs
                    // 안전 영역에 더하면 TabView 안의 목록까지 전해지지 않는다. 목록은 홈 표시줄의 자리를 스스로 비운다.
                    .contentMargins(.bottom, max(0, menuHeight + GlassMenu.gapAbove - window.safeAreaInsets.bottom), for: .scrollContent)
                if selection.isOn {
                    SelectionActions(selection: selection)
                } else {
                    GlassMenu(state: $menu)
                        .onGeometryChange(for: CGFloat.self) {
                            $0.size.height
                        } action: {
                            menuHeight = $0
                        }
                }
            }
            .animation(.default, value: selection.isOn)
            // 메뉴는 시스템의 탭 막대처럼 홈 표시줄의 자리까지 내려간다.
            .ignoresSafeArea(.container, edges: .bottom)
        }
        .task { await store.follow(library) }
        .onChange(of: store.photos) { if let viewer, let photos = photos(in: viewer.source) { viewer.update(to: photos.photos) } }
        .onChange(of: photos(in: grid)) { _, photos in if let photos { selection.update(to: photos.photos) } }
        .fullScreenCover(item: $viewer) { viewer in
            ViewerScreen(model: viewer, cellSpace: cellSpace, theme: theme)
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
                photos: store.photos, library: library, isPartial: isPartial, selection: selection, opened: opened(from: .all),
                cellSpace: cellSpace
            ) { open($0, from: .all) }
        case .calendar:
            // 넘어가는 도중에 다른 날을 눌러도 하루만 열린다.
            CalendarScreen(calendar: store.calendar, library: library) { menu.pages = [.day($0)] }
        case .map: MapScreen()
        case .albums: AlbumsScreen()
        }
    }

    @ViewBuilder private func screen(for page: Page) -> some View {
        switch page {
        case .day(let day):
            DayScreen(
                day: day, calendar: store.calendar, library: library, selection: selection, opened: opened(from: .day(day)),
                cellSpace: cellSpace
            ) {
                // 뒤로 가기와 함께 누르면 닫히고 있는 격자도 누름을 받는다.
                if menu.pages.contains(page) { open($0, from: .day(day)) }
            }
        case .more(.favorites): FavoritesScreen()
        case .more(.trash): TrashScreen()
        case .more(.settings): SettingsScreen()
        case .more(.about): AboutScreen()
        case .crashLog: CrashLogScreen()
        case .privacy: PrivacyScreen()
        case .licenses: LicenseScreen()
        }
    }

    private func pages(on tab: MenuTab) -> Binding<[Page]> {
        Binding(get: { menu[tab] }, set: { menu[tab] = $0 })
    }

    // MARK: 격자와 전체 화면

    /// 지금 보고 있는 격자. 그 안의 사진만 고른다.
    private var grid: GridSource {
        if case .day(let day) = menu.pages.last { .day(day) } else { .all }
    }

    private func photos(in source: GridSource) -> PhotosByDay? {
        switch source {
        case .all: store.photos
        case .day(let day): store.calendar?.photos(on: day)
        }
    }

    private func open(_ photo: Photo.ID, from source: GridSource) {
        viewer = ViewerModel(photos: photos(in: source)?.photos ?? [], opened: photo, in: source, library: library)
    }

    /// 그 격자에서 열어 전체 화면으로 보고 있는 사진.
    private func opened(from source: GridSource) -> Photo.ID? {
        viewer?.source == source ? viewer?.seenID : nil
    }
}
