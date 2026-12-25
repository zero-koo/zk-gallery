#if DEBUG
    import UIKit

    /// UI 테스트가 켤 때 정하는 권한과 사진. `-fakePhotoAccess partial -fakePhotos 12`
    /// `-fakePhotoAccessAfterReturn` 은 앱을 떠났다 돌아왔을 때의 권한이다. 앞의 테스트가 바꾼 설정은 지우고, `-keepsSettings YES` 면 둔다.
    final class FakePhotoLibrary: PhotoLibrary {
        private(set) var access: PhotoAccess
        private let count: Int
        private var added: [Photo] = []
        let changes: AsyncStream<Void>
        private let change: AsyncStream<Void>.Continuation

        init?(arguments: UserDefaults) {
            guard let access = Self.access("fakePhotoAccess", in: arguments) else { return nil }
            if !arguments.bool(forKey: "keepsSettings"), let app = Bundle.main.bundleIdentifier {
                arguments.removePersistentDomain(forName: app)
            }
            self.access = access
            count = arguments.integer(forKey: "fakePhotos")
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
            added = (0..<3).map { Photo(id: "new \($0)", taken: .now, modified: nil, isFavorite: false) }
            change.yield()
        }

        /// 어제부터 거꾸로 하루에 1장에서 13장까지. 일곱째마다 별이 있다. [pickPhotos] 로 더한 사진이 가장 최근이다.
        func photos() async -> [Photo] {
            var day = Calendar.current.startOfDay(for: .now).addingTimeInterval(12 * 3600)
            var left = 0
            return added
                + (0..<count).reversed().map { index in
                    if left == 0 {
                        left = [4, 1, 7, 13, 2, 5][index % 6]
                        day = Calendar.current.date(byAdding: .day, value: -1, to: day) ?? day
                    }
                    left -= 1
                    return Photo(id: "\(index)", taken: day.addingTimeInterval(Double(left)), modified: nil, isFavorite: index % 7 == 0)
                }
        }

        func thumbnails(of photo: Photo.ID, side: Int) -> AsyncStream<UIImage> {
            AsyncStream { continuation in
                let hue = CGFloat((Int(photo) ?? 0) * 37 % 100) / 100
                let size = CGSize(width: 8, height: 8)
                continuation.yield(
                    UIGraphicsImageRenderer(size: size).image { context in
                        UIColor(hue: hue, saturation: 0.5, brightness: 0.8, alpha: 1).setFill()
                        context.fill(CGRect(origin: .zero, size: size))
                    }
                )
                continuation.finish()
            }
        }

        private static func access(_ key: String, in arguments: UserDefaults) -> PhotoAccess? {
            switch arguments.string(forKey: key) {
            case nil: nil
            case "notAsked": .notAsked
            case "full": .full
            case "partial": .partial
            case "denied": .denied
            case "restricted": .restricted
            case let unknown?: preconditionFailure("\(key) \(unknown)")
            }
        }
    }
#endif
