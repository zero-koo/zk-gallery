#if DEBUG
    import UIKit

    /// UI 테스트가 켤 때 정하는 권한. `-fakePhotoAccess partial -fakePickedPhotos 12`
    /// `-fakePhotoAccessAfterReturn` 은 앱을 떠났다 돌아왔을 때의 권한이다.
    final class FakePhotoLibrary: PhotoLibrary {
        private(set) var access: PhotoAccess
        let changes: AsyncStream<Void>
        private let change: AsyncStream<Void>.Continuation

        init?(arguments: UserDefaults) {
            guard let access = Self.access("fakePhotoAccess", in: arguments) else { return nil }
            self.access = access
            (changes, change) = AsyncStream.makeStream()

            guard let later = Self.access("fakePhotoAccessAfterReturn", in: arguments) else { return }
            Task {
                for await _ in NotificationCenter.default.notifications(named: UIApplication.didEnterBackgroundNotification).map({ _ in }) {
                    self.access = later
                }
            }
        }

        func requestAccess() async {}

        func pickPhotos() {
            access = .partial(picked: 3)
            change.yield()
        }

        private static func access(_ key: String, in arguments: UserDefaults) -> PhotoAccess? {
            switch arguments.string(forKey: key) {
            case nil: nil
            case "notAsked": .notAsked
            case "full": .full
            case "partial": .partial(picked: arguments.integer(forKey: "fakePickedPhotos"))
            case "denied": .denied
            case "restricted": .restricted
            case let unknown?: preconditionFailure("\(key) \(unknown)")
            }
        }
    }
#endif
