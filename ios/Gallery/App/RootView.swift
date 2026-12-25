import SwiftUI

struct RootView: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    @State private var store = PhotoStore()
    @State private var menu = MenuState()
    @State private var menuHeight: CGFloat = 0

    var body: some View {
        GeometryReader { window in
            ZStack(alignment: .bottom) {
                tabs
                    // 안전 영역에 더하면 TabView 안의 목록까지 전해지지 않는다. 목록은 홈 표시줄의 자리를 스스로 비운다.
                    .contentMargins(.bottom, max(0, menuHeight + GlassMenu.gapAbove - window.safeAreaInsets.bottom), for: .scrollContent)
                GlassMenu(state: $menu)
                    .onGeometryChange(for: CGFloat.self) {
                        $0.size.height
                    } action: {
                        menuHeight = $0
                    }
            }
            // 메뉴는 시스템의 탭 막대처럼 홈 표시줄의 자리까지 내려간다.
            .ignoresSafeArea(.container, edges: .bottom)
        }
        .task { await store.follow(library) }
        .task { await store.followClock(library) }
    }

    /// 탭 막대는 감추고 자리마다 보던 상태를 지키는 데만 쓴다. 메뉴는 막대로 만들 수 없다(docs/specs/ios-v1.md 의 메뉴와 테마).
    private var tabs: some View {
        TabView(selection: .constant(menu.tab)) {
            ForEach(MenuTab.allCases, id: \.self) { tab in
                Tab(value: tab) {
                    NavigationStack {
                        screen(for: tab)
                            .navigationDestination(item: more(on: tab)) { MoreScreen(item: $0) }
                    }
                    .toolbarVisibility(.hidden, for: .tabBar)
                }
            }
        }
    }

    @ViewBuilder private func screen(for tab: MenuTab) -> some View {
        switch tab {
        case .photos: PhotosScreen(photos: store.photos, library: library, isPartial: isPartial)
        case .calendar: CalendarScreen()
        case .map: MapScreen()
        case .albums: AlbumsScreen()
        }
    }

    private func more(on tab: MenuTab) -> Binding<MoreItem?> {
        Binding(
            get: { menu.tab == tab ? menu.more : nil },
            set: { if menu.tab == tab { menu.more = $0 } }
        )
    }
}
