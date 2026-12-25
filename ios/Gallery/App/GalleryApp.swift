import SwiftUI

@main
struct GalleryApp: App {
    private let library: any PhotoLibrary = {
        #if DEBUG
            if let fake = FakePhotoLibrary(arguments: .standard) { return fake }
        #endif
        return PhotoKitLibrary()
    }()

    var body: some Scene {
        WindowGroup {
            PhotoAccessGate(library: library)
        }
    }
}
