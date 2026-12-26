import Foundation

/// iOS 가 앱을 끝냈다가 되살려도 돌아올 자리. 앱에서 눈을 돌릴 때 담는다.
/// 찍은 곳은 담지 않는다. 지도의 자리도 사진에서 얼마나 떨어져 있는지로 적는다.
struct SeenPlaces: Codable {
    var menu = MenuState()
    var photos: HeldPhoto?
    var calendar: HeldWeek?
    var albums: HeldAlbums?
    /// 쌓인 화면마다 그 격자의 자리.
    var pages: [Page: HeldPhoto] = [:]
    var map: HeldMap?
    var viewer: HeldViewer?
    var chosen: HeldChoice?
}

/// 보던 자리를 앱의 폴더에 담고 꺼낸다. 되살아난 창에 시스템이 돌려주는 `@SceneStorage` 는 빈 채로 올 때가 있어 쓰지 않는다.
final class SeenPlacesFile {
    /// 켤 때 되살릴 자리. 켜 있는 동안에는 마지막으로 물러날 때의 자리다.
    private(set) var last: SeenPlaces
    private let folder: URL
    private static let file = "places.json"

    init(folder: URL = AppFolder.url) {
        self.folder = folder
        NSLog("DBG start file=%d", FileManager.default.fileExists(atPath: folder.appending(path: Self.file).path) ? 1 : 0)
        last = AppFolder.read(SeenPlaces.self, from: Self.file, in: folder) ?? SeenPlaces()
    }

    func save(_ places: SeenPlaces) {
        last = places
        NSLog("DBG save viewer=%d", places.viewer == nil ? 0 : 1)
        AppFolder.write(places, to: Self.file, in: folder)
    }

    /// 다음에 켜면 처음 자리에서 시작한다.
    func forget() { NSLog("DBG forget"); try? FileManager.default.removeItem(at: folder.appending(path: Self.file)) }
}

/// 목록 하나가 보고 있는 자리. 넘길 때마다 바뀌므로 화면이 지켜보지 않는다.
final class KeptPlace<Held> {
    private(set) var held: Held?
    private var isRestored: Bool

    init(restored: Held? = nil) {
        held = restored
        isRestored = restored != nil
    }

    func keep(_ held: Held?) {
        self.held = held
        isRestored = false
    }

    /// 되살린 자리. 목록이 처음 놓일 때 한 번만 준다.
    func takeRestored() -> Held? {
        defer { isRestored = false }
        return isRestored ? held : nil
    }
}

/// 목록마다 보고 있는 자리.
final class KeptPlaces {
    let photos: KeptPlace<HeldPhoto>
    let calendar: KeptPlace<HeldWeek>
    let albums: KeptPlace<HeldAlbums>
    private var pages: [Page: KeptPlace<HeldPhoto>]

    init(restored seen: SeenPlaces) {
        photos = KeptPlace(restored: seen.photos)
        calendar = KeptPlace(restored: seen.calendar)
        albums = KeptPlace(restored: seen.albums)
        pages = seen.pages.mapValues { KeptPlace(restored: $0) }
    }

    func grid(on page: Page) -> KeptPlace<HeldPhoto> {
        let kept = pages[page] ?? KeptPlace()
        pages[page] = kept
        return kept
    }

    /// 닫은 화면의 자리는 담지 않는다.
    func places(on open: [Page]) -> [Page: HeldPhoto] {
        pages.filter { open.contains($0.key) }.compactMapValues(\.held)
    }
}
