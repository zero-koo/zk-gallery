import Testing
import UIKit

@testable import Gallery

/// 넘기고 키우는 동안 무엇을 iCloud 에서 받으려 하고 무엇을 알리는지.
@Suite(.timeLimit(.minutes(1))) struct PhotoPagerTests {
    private let library = AskedLibrary()
    private let pager: PhotoPagerView<Photo>
    private let shown = Shown()

    private final class Shown { var loading = PhotoLoading.ready }

    init() {
        pager = PhotoPagerView(pictures: library)
        pager.frame = CGRect(x: 0, y: 0, width: 400, height: 800)
        pager.onLoading = { [shown] in shown.loading = $0 }
    }

    @Test func onlyThePhotoBeingSeenMayDownload() async {
        open()
        await until { Set(library.asked.map(\.photo)).count == 3 }
        #expect(Set(library.downloads.map(\.photo)) == ["4-1"])

        library.asked = []
        pager.move(to: 1.4)
        pager.move(to: 1.9)
        await until { !library.asked.isEmpty }
        #expect(library.downloads.isEmpty)

        pager.glide(to: 2)
        await until { !library.downloads.isEmpty }
        #expect(Set(library.downloads.map(\.photo)) == ["3-1"])
    }

    @Test func keepsTheFailureAfterTurningHalfwayAndBack() async {
        library.steps = [.notReceived]
        open()
        await until { shown.loading == .notReceived }

        pager.move(to: 1.6)
        #expect(shown.loading == .ready)
        pager.move(to: 1)
        #expect(shown.loading == .notReceived)
    }

    @Test func doesNotDownloadAgainByItselfAfterAFailure() async {
        library.steps = [.notReceived]
        open()
        await until { shown.loading == .notReceived }

        library.asked = []
        zoom(to: 3)
        await until { !library.asked.isEmpty }
        #expect(library.downloads.isEmpty)
        #expect(shown.loading == .notReceived)

        library.steps = []
        pager.retry()
        #expect(shown.loading == .ready)
        await until { !library.downloads.isEmpty }
    }

    @Test func comesBackToTheZoomedPart() async throws {
        pager.restoredZoom = PhotoZoom(scale: 4, x: 0.5, y: 0.4)
        open()
        let looking = try #require(pager.looking)
        #expect(looking.scale == 4)
        #expect(abs(looking.x - 0.5) < 0.01)
        #expect(abs(looking.y - 0.4) < 0.01)
        await until { library.asked.contains { $0.part != nil } }

        pager.move(to: 2)
        pager.glide(to: 2)
        #expect(pager.looking?.scale == 1)
    }

    @Test func readsOnlyTheSeenPartWhenZoomedAndStopsWhenZoomedOut() async throws {
        open()
        await until { !library.downloads.isEmpty }
        library.steps = [.receiving(0.3)]
        library.staysOpen = true
        zoom(to: 4)
        await until { shown.loading == .receiving(0.3) }
        let part = try #require(library.downloads.last?.part)
        #expect(abs(part.width - 0.25) < 0.01)

        zoom(to: 1)
        #expect(shown.loading == .ready)
    }

    /// 미끄러지는 동안 앞에 사진이 더해져도 두 장의 사이에 멈추지 않는다.
    @Test func settlesOnAPhotoWhenTheListChangesWhileGliding() async {
        let photos = photos
        open()
        var place: CGFloat = 1
        pager.onMove = { place = $0 }
        pager.glide(to: 3)
        await until { place > 1.2 }
        let near = Int(place.rounded())
        pager.show(ViewerPages([.taken(day: 6, hour: 1)] + photos, current: photos[near].id))
        await until { place == CGFloat(near + 1) }
    }

    private var photos: [Photo] { [5, 4, 3, 2].map { .taken(day: $0, hour: 1) } }

    private func open() {
        pager.show(ViewerPages(photos, current: "4-1"))
        pager.layoutIfNeeded()
    }

    /// 손으로 벌린 것처럼 보고 있는 장을 키운다.
    private func zoom(to scale: CGFloat) {
        guard let zoom = scrolls(in: pager).first(where: { $0.maximumZoomScale > 1 && $0.convert($0.bounds, to: pager).midX == 200 })
        else { return }
        zoom.zoomScale = scale
        zoom.delegate?.scrollViewDidEndZooming?(zoom, with: nil, atScale: scale)
    }

    private func scrolls(in view: UIView) -> [UIScrollView] {
        view.subviews.flatMap { [$0 as? UIScrollView].compactMap(\.self) + scrolls(in: $0) }
    }

    /// 화면을 그릴 때마다 움직이는 것이 있어 시간을 흘려보낸다.
    private func until(_ condition: () -> Bool) async {
        while !condition() { try? await Task.sleep(for: .milliseconds(5)) }
    }
}

private final class AskedLibrary: PhotoLibrary {
    var asked: [(photo: Photo.ID, part: CGRect?, mayDownload: Bool)] = []
    var steps: [ImageStep] = []
    var staysOpen = false
    var downloads: [(photo: Photo.ID, part: CGRect?, mayDownload: Bool)] { asked.filter(\.mayDownload) }
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    func image(of photo: Photo.ID, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
        asked.append((photo, wanted.part, wanted.mayDownload))
        return AsyncStream { [steps, staysOpen] continuation in
            for step in steps { continuation.yield(step) }
            if !staysOpen { continuation.finish() }
        }
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { [] }
    func places() async -> [Photo.ID: Place] { [:] }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> { AsyncStream { $0.finish() } }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] { [:] }
    func setFavorite(_: Bool, of _: [Photo.ID]) async -> Bool { true }
    func delete(_: [Photo.ID]) async -> DeleteResult { .failed }
}
