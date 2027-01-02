#if DEBUG
    import SwiftUI

    /// UI 테스트가 켤 때 정하는 권한과 사진. `-fakePhotoAccess partial -fakePhotos 12`
    /// `-fakePhotoDays 0,3,-40` 은 오늘과 사흘 전, 40일 뒤에 두 장씩 넣는다.
    /// `-fakePhotoAccessAfterReturn` 은 앱을 떠났다 돌아왔을 때의 권한이다. 앞의 테스트가 바꾼 설정은 지우고, `-keepsSettings YES` 면 둔다.
    /// `-fakeStall 0.1` 은 메인 스레드를 0.1초씩 거듭 멈춘다. 느린 기기에서만 어긋나는 순서를 본다. `-fakeHang` 은 `FakeHang` 에 있다.
    final class FakePhotoLibrary: PhotoLibrary {
        private(set) var access: PhotoAccess
        private let count: Int
        /// 며칠 전에 찍었는지. 음수면 앞날이다.
        private let days: [Int]
        private var added: [Photo] = []
        private var favorites: [Photo.ID: Bool] = [:]
        private var deleted: Set<Photo.ID> = []
        private let originals: Originals
        private let spread: FakePlaces
        private var hasFailed = false
        /// `-fakeGoneWhenReading 293,299,294` 면 293 을 크게 읽기 시작할 때 나머지가 다른 곳에서 지워진다.
        /// 옆 사진은 지금 사진이 반을 넘어올 때 읽으므로, 넘기는 도중에 목록이 바뀐다.
        private var goneWhenReading: [Photo.ID]
        let cancelsDeleting: Bool
        var fakeAlbums: FakeAlbums
        private var listeners: [AsyncStream<Void>.Continuation] = []

        var changes: AsyncStream<Void> {
            let (changes, listener) = AsyncStream<Void>.makeStream()
            listeners.append(listener)
            return changes
        }

        func announce() { for listener in listeners { listener.yield() } }

        init?(arguments: UserDefaults) {
            guard let access = Self.access("fakePhotoAccess", in: arguments) else { return nil }
            if !arguments.bool(forKey: "keepsSettings") {
                try? FileManager.default.removeItem(at: AppFolder.url)
                FakeTags.seed(from: arguments)
            }
            self.access = access
            count = arguments.integer(forKey: "fakePhotos")
            days = (arguments.string(forKey: "fakePhotoDays") ?? "").split(separator: ",").compactMap { Int($0) }
            originals = Originals(in: arguments)
            spread = FakePlaces(in: arguments)
            goneWhenReading = (arguments.string(forKey: "fakeGoneWhenReading") ?? "").split(separator: ",").map(String.init)
            cancelsDeleting = arguments.bool(forKey: "fakeCancelsDeleting")
            fakeAlbums = FakeAlbums(arguments: arguments)

            let stall = arguments.double(forKey: "fakeStall")
            if stall > 0 {
                Task {
                    while true {
                        usleep(UInt32(stall * 1_000_000))
                        try? await Task.sleep(for: .milliseconds(5))
                    }
                }
            }

            let hang = arguments.double(forKey: "fakeHang")
            if hang > 0 { FakeHang.start(hang) }

            guard let later = Self.access("fakePhotoAccessAfterReturn", in: arguments) else { return }
            Task {
                for await _ in NotificationCenter.default.notifications(named: UIApplication.didEnterBackgroundNotification).map({ _ in }) {
                    self.access = later
                }
            }
        }

        func requestAccess() async {}

        func pickPhotos() {
            added = (0..<3).map { Photo(id: "new \($0)", taken: .now, modified: nil, isFavorite: false, size: Self.size) }
            announce()
        }

        /// 어제부터 거꾸로 하루에 1장에서 13장까지. 일곱째마다 별이 있다. [pickPhotos] 로 더한 사진이 가장 최근이다.
        func photos() async -> [Photo] {
            var day = Calendar.current.startOfDay(for: .now).addingTimeInterval(12 * 3600)
            var left = 0
            let all =
                added + photosOnDays
                + (0..<count).reversed().map { index in
                    if left == 0 {
                        left = [4, 1, 7, 13, 2, 5][index % 6]
                        day = Calendar.current.date(byAdding: .day, value: -1, to: day) ?? day
                    }
                    left -= 1
                    return Photo(
                        id: "\(index)", taken: day.addingTimeInterval(Double(left)), modified: nil,
                        isFavorite: favorites["\(index)"] ?? (index % 7 == 0), size: Self.size)
                }
            return all.filter { !deleted.contains($0.id) }
        }

        private var photosOnDays: [Photo] {
            let noon = Calendar.current.startOfDay(for: .now).addingTimeInterval(12 * 3600)
            return days.flatMap { ago in
                (0..<2).map { index in
                    let id = "\((ago + 1000) * 10 + index)"
                    let day = Calendar.current.date(byAdding: .day, value: -ago, to: noon) ?? noon
                    return Photo(
                        id: id, taken: day.addingTimeInterval(-Double(index)), modified: nil, isFavorite: favorites[id] ?? false,
                        size: Self.size)
                }
            }
        }

        func places() async -> [Photo.ID: Place] {
            let all = await photos().compactMap { photo in Int(photo.id).flatMap(spread.place).map { (photo.id, $0) } }
            return Dictionary(uniqueKeysWithValues: all)
        }

        func image(of photo: Photo.ID, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
            if photo == goneWhenReading.first {
                deleted.formUnion(goneWhenReading.dropFirst())
                goneWhenReading = []
                announce()
            }
            let picture = Self.picture(of: photo, part: wanted.part)
            return AsyncStream { continuation in
                continuation.yield(.image(picture))
                switch wanted.mayDownload ? originals : .local {
                case .receiving: continuation.yield(.receiving(0.4))
                case .notReceived where !hasFailed:
                    hasFailed = true
                    continuation.yield(.notReceived)
                    continuation.finish()
                case .deleted where !hasFailed:
                    hasFailed = true
                    deleted.insert(photo)
                    announce()
                    continuation.finish()
                default: continuation.finish()
                }
            }
        }

        func original(of photo: Photo.ID) -> AsyncStream<FileStep> {
            switch originals {
            case .receiving: return AsyncStream { $0.yield(.receiving(0.4)) }
            case .notReceived where !hasFailed:
                hasFailed = true
                return AsyncStream {
                    $0.yield(.failed)
                    $0.finish()
                }
            default: break
            }
            let folder = OpenedPhotos.shareFolder.appending(path: UUID().uuidString, directoryHint: .isDirectory)
            let file = folder.appending(path: "photo-\(photo).png")
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            try? Self.picture(of: photo, part: nil).pngData()?.write(to: file)
            return AsyncStream { continuation in
                continuation.yield(.file(file))
                continuation.finish()
            }
        }

        func details(of photo: Photo.ID) async -> PhotoDetails? {
            guard let photo = await photos().first(where: { $0.id == photo }) else { return nil }
            return PhotoDetails(taken: photo.taken, name: "IMG_\(photo.id).HEIC", size: photo.size, bytes: 2_400_000, albums: ["여름", "가족"])
        }

        func abilities(for photos: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] {
            Dictionary(uniqueKeysWithValues: photos.map { ($0, PhotoAbilities(canFavorite: true, canDelete: true, canTag: true)) })
        }

        func setFavorite(_ isFavorite: Bool, of photos: [Photo.ID]) async -> Bool {
            for photo in photos { favorites[photo] = isFavorite }
            announce()
            return true
        }

        func delete(_ photos: [Photo.ID]) async -> DeleteResult {
            guard !cancelsDeleting else { return .cancelled }
            deleted.formUnion(photos)
            announce()
            return .deleted
        }

        private static let size = CGSize(width: 4000, height: 3000)

        /// 바둑판과 번호. 어느 사진의 어디를 보는지 알 수 있다.
        private static func picture(of photo: Photo.ID, part: CGRect?) -> UIImage {
            let whole = CGSize(width: 1200, height: 900)
            let part = part ?? CGRect(x: 0, y: 0, width: 1, height: 1)
            let shown = CGSize(width: whole.width * part.width, height: whole.height * part.height)
            return UIGraphicsImageRenderer(size: shown).image { context in
                context.cgContext.translateBy(x: -part.minX * whole.width, y: -part.minY * whole.height)
                let hue = CGFloat((Int(photo) ?? 0) * 37 % 100) / 100
                UIColor(hue: hue, saturation: 0.5, brightness: 0.8, alpha: 1).setFill()
                context.fill(CGRect(origin: .zero, size: whole))
                UIColor(hue: hue, saturation: 0.5, brightness: 0.65, alpha: 1).setFill()
                for index in 0..<108 where (index % 12 + index / 12) % 2 == 0 {
                    context.fill(CGRect(x: index % 12 * 100, y: index / 12 * 100, width: 100, height: 100))
                }
                (photo as NSString).draw(
                    at: CGPoint(x: 480, y: 330),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 200), .foregroundColor: UIColor.white])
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

        /// 크게 열거나 공유하려고 원본을 받을 때 일어나는 일. `-fakeOriginals notReceived`
        private enum Originals: String {
            case local
            /// 받다가 멈춘다.
            case receiving
            /// 처음 한 번 실패한다.
            case notReceived
            /// 처음 한 장이 다른 곳에서 지워진다.
            case deleted

            init(in arguments: UserDefaults) {
                let name = arguments.string(forKey: "fakeOriginals") ?? Self.local.rawValue
                guard let known = Self(rawValue: name) else { preconditionFailure("fakeOriginals \(name)") }
                self = known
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

    /// 시뮬레이터에서는 화면을 녹화해도 앱이 알지 못한다. `-fakeCapture YES` 면 녹화하는 것으로 안다.
    struct FakeCapture: ViewModifier {
        func body(content: Content) -> some View {
            if UserDefaults.standard.bool(forKey: "fakeCapture") {
                content.environment(\.isSceneCaptured, true)
            } else {
                content
            }
        }
    }
#endif
