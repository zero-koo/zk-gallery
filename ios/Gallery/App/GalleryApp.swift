import SwiftUI

@main
struct GalleryApp: App {
    private let library: any PhotoLibrary = {
        #if DEBUG
            if let fake = FakePhotoLibrary(arguments: .standard) { return fake }
        #endif
        return PhotoKitLibrary()
    }()

    /// 가짜 사진이 앞의 테스트의 설정을 지운 뒤에 읽는다.
    @State private var settings = Settings()

    init() {
        // 공유하는 도중에 앱이 꺼졌으면 꺼낸 원본이 남아 있다.
        try? FileManager.default.removeItem(at: OpenedPhotos.shareFolder)
    }

    var body: some Scene {
        WindowGroup {
            PhotoAccessGate(library: library)
                .environment(settings)
        }
    }
}
