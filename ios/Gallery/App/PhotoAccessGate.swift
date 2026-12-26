import SwiftUI

/// 볼 수 있는 사진이 있을 때만 앱의 화면을 둔다. 권한이 꺼지면 화면이 쥔 것도 함께 버린다.
struct PhotoAccessGate: View {
    private let library: any PhotoLibrary
    private let places: SeenPlacesFile
    @State private var access: PhotoAccess
    @Environment(\.scenePhase) private var scenePhase

    init(library: any PhotoLibrary, places: SeenPlacesFile) {
        self.library = library
        self.places = places
        _access = State(initialValue: library.access)
    }

    var body: some View {
        content
            // 사용자가 앱을 쓸어 껐다. 이미 멈춘 앱을 끄면 오지 않는다.
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.willTerminateNotification)) { _ in NSLog("DBG willTerminate"); places.forget() }
            // iOS 는 설정에서 권한이 바뀐 것을 따로 알려 주지 않는다.
            .onChange(of: scenePhase) {
                if scenePhase == .active { access = library.access }
            }
    }

    @ViewBuilder private var content: some View {
        switch access {
        // 한 갈래로 두어야 전체와 일부 사이를 오가도 보던 화면이 남는다.
        case .full, .partial: RootView(library: library, isPartial: access == .partial, places: places)
        case .notAsked: AskPermissionScreen(onAllow: ask)
        case .denied: OpenSettingsScreen()
        case .restricted: RestrictedScreen()
        }
    }

    private func ask() {
        Task {
            await library.requestAccess()
            access = library.access
        }
    }
}
