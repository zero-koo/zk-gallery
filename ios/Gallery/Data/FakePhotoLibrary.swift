#if DEBUG
    import Foundation

    /// 시뮬레이터에서 만들 수 없는 권한 상태를 UI 테스트가 켤 때 정한다. `-fakePhotoAccess partial -fakePickedPhotos 12`
    final class FakePhotoLibrary: PhotoLibrary {
        private(set) var access: PhotoAccess
        let changes: AsyncStream<Void>
        private let change: AsyncStream<Void>.Continuation

        init(access: PhotoAccess) {
            self.access = access
            (changes, change) = AsyncStream.makeStream()
        }

        convenience init?(arguments: UserDefaults) {
            switch arguments.string(forKey: "fakePhotoAccess") {
            case "full": self.init(access: .full)
            case "partial": self.init(access: .partial(picked: arguments.integer(forKey: "fakePickedPhotos")))
            case "restricted": self.init(access: .restricted)
            default: return nil
            }
        }

        func requestAccess() async {}

        func pickPhotos() {
            access = .partial(picked: 3)
            change.yield()
        }
    }
#endif
