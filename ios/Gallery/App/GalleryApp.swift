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

    var body: some Scene {
        WindowGroup {
            PhotoAccessGate(library: library)
                .environment(settings)
        }
    }
}
