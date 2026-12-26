import SwiftUI

@main
struct GalleryApp: App {
    private let library: any PhotoLibrary = {
        #if DEBUG
            if let fake = FakePhotoLibrary(arguments: .standard) { return fake }
        #endif
        return PhotoKitLibrary()
    }()

    /// 가짜 사진이 앞의 테스트의 설정과 보던 자리를 지운 뒤에 읽는다.
    @State private var settings: Settings
    @State private var crashLog: CrashLog
    private let places: SeenPlacesFile

    init() {
        let settings = Settings()
        places = SeenPlacesFile()
        _settings = State(initialValue: settings)
        let crashLog = CrashLog(settings: settings)
        #if DEBUG
            if UserDefaults.standard.bool(forKey: "fakeCrash") { crashLog.add(CrashReport.reports(in: FakeCrash.payload)) }
        #endif
        _crashLog = State(initialValue: crashLog)
        // 공유하는 도중에 앱이 꺼졌으면 꺼낸 원본이 남아 있다.
        try? FileManager.default.removeItem(at: OpenedPhotos.shareFolder)
    }

    var body: some Scene {
        WindowGroup {
            PhotoAccessGate(library: library, places: places)
                .environment(settings)
                .environment(crashLog)
                .preferredColorScheme(settings.values.theme.colorScheme)
                #if DEBUG
                    .environment(\.hidesByItself, !UserDefaults.standard.bool(forKey: "fakeStaysShown"))
                #endif
        }
    }
}

extension EnvironmentValues {
    /// 알림과 빠른 넘김 손잡이처럼 잠깐 보이는 것이 스스로 사라지는지.
    /// UI 테스트는 `-fakeStaysShown YES` 로 남겨 둔다. 시뮬레이터가 멈춘 사이에 사라지면 테스트가 보지 못한다.
    @Entry var hidesByItself = true
}

extension Theme {
    /// nil 이면 기기의 설정을 따른다.
    fileprivate var colorScheme: ColorScheme? {
        switch self {
        case .device: nil
        case .light: .light
        case .dark: .dark
        }
    }
}
