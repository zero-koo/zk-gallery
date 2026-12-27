import Foundation
import MapKit
import Testing

@testable import Gallery

/// iOS 가 앱을 끝냈다가 되살릴 때 쓰는 값.
struct SeenPlacesTests {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
    private let day = Page.day(Day(.now, in: .current))
    private let held = HeldPhoto(photo: PhotoMark(.taken(day: 4, hour: 1)), y: 3, part: 0.25)

    @Test func comesBackWithTheScreensAndTheirPlaces() {
        defer { try? FileManager.default.removeItem(at: folder) }
        var seen = SeenPlaces()
        seen.menu.go(to: .calendar)
        seen.menu.pages = [day]
        seen.pages = [day: held]
        seen.photos = held
        seen.viewer = HeldViewer(photo: held.photo, zoom: PhotoZoom(scale: 3, x: 0.2, y: 0.7), showsInfo: true)
        seen.chosen = HeldChoice(photos: ["4-1"])
        seen.albums = HeldAlbums(side: .tags, tags: HeldTags(open: [UUID()], search: "가족", top: UUID()))
        seen.map = HeldMap(selected: PlaceKey(photo: "4-1", level: 7))
        SeenPlacesFile(folder: folder).save(seen)

        let back = SeenPlacesFile(folder: folder).last
        #expect(back.menu == seen.menu)
        #expect(back.pages == seen.pages)
        #expect(back.photos == held)
        #expect(back.viewer == seen.viewer)
        #expect(back.chosen == seen.chosen)
        #expect(back.albums == seen.albums)
        #expect(back.map == seen.map)
    }

    @Test func startsOverWhenForgottenOrUnreadable() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        var seen = SeenPlaces()
        seen.menu.go(to: .albums)
        let file = SeenPlacesFile(folder: folder)
        file.save(seen)
        file.forget()
        #expect(SeenPlacesFile(folder: folder).last.menu.tab == .photos)

        file.save(seen)
        try Data(#"{"menu":{"tab":"gone"}}"#.utf8).write(to: folder.appending(path: "places.json"))
        #expect(SeenPlacesFile(folder: folder).last.menu.tab == .photos)
    }

    @Test func aClosedScreenOpensFromTheTopAgain() {
        let kept = KeptPlaces(restored: SeenPlaces(pages: [day: held]))
        #expect(kept.grid(on: day).takeRestored() == held)
        kept.grid(on: day).keep(held)

        #expect(kept.places(on: [day]) == [day: held])
        #expect(kept.places(on: []).isEmpty)
        #expect(kept.grid(on: day).takeRestored() == nil)
    }

    @Test func aPlaceNotSeenYetIsKeptForTheNextTime() {
        #expect(KeptPlaces(restored: SeenPlaces(pages: [day: held])).places(on: [day]) == [day: held])
    }

    @Test(arguments: [(6, "5-1"), (4, "3-1"), (1, "2-1")]) func findsTheNearestPhotoWhenItIsGone(day: Int, nearest: Photo.ID) throws {
        let photos: [Photo] = [5, 3, 2].map { .taken(day: $0, hour: 1) }
        let place = try #require(photos.place(nearest: PhotoMark(.taken(day: day, hour: 1))))
        #expect(photos[place].id == nearest)
        #expect([Photo]().place(nearest: PhotoMark(photos[0])) == nil)
    }

    // MARK: 지도

    private let clusters = PlaceClusters(
        [.taken(day: 2, hour: 1), .taken(day: 1, hour: 1)],
        places: ["2-1": Place(latitude: 10, longitude: 20)!, "1-1": Place(latitude: 30, longitude: 50)!])

    @Test func theMapComesBackAroundThePhotoInAnotherWindow() throws {
        let spot = HeldSpot(photo: "1-1", x: 40, y: -25, world: 60000, isPicked: false)
        let screen = map(HeldMap(spot: spot), size: CGSize(width: 1000, height: 700))

        let photo = try #require(clusters.cluster(with: "1-1", level: PlaceClusters.lastLevel)).spot
        let at = screen.map.convert(photo.coordinate, toPointTo: screen.map)
        #expect(abs(at.x - 460) < 1.5)
        #expect(abs(at.y - 375) < 1.5)

        let held = try #require(screen.held)
        #expect(held.photo == "1-1")
        #expect(abs(held.x - spot.x) < 1.5)
        #expect(abs(held.y - spot.y) < 1.5)
        #expect(abs(held.world / spot.world - 1) < 0.01)
    }

    @Test func theMapShowsEverythingWhenThePhotoIsGone() {
        let screen = map(
            HeldMap(spot: HeldSpot(photo: "gone", x: 0, y: 0, world: 60000, isPicked: false)), size: CGSize(width: 400, height: 800))
        #expect(screen.held == nil)
        #expect(screen.map.wholeRect.width > MKMapSize.world.width / 20)
    }

    @Test func aMovedMapStaysCenteredWhenTheWindowChanges() throws {
        let screen = map(
            HeldMap(spot: HeldSpot(photo: "1-1", x: 40, y: -25, world: 60000, isPicked: false)), size: CGSize(width: 1000, height: 700))
        let before = screen.map.wholeRect
        screen.map.frame.size = CGSize(width: 375, height: 780)
        screen.map.layoutIfNeeded()

        let after = screen.map.wholeRect
        #expect(abs(after.midX - before.midX) < before.width / 100)
        #expect(abs(after.midY - before.midY) < before.width / 100)
        #expect(abs((after.width / 375) / (before.width / 1000) - 1) < 0.02)
    }

    private func map(_ held: HeldMap, size: CGSize) -> MapOnScreen {
        let screen = MapOnScreen(
            MapCanvas(
                model: MapModel(restored: held), clusters: clusters, start: clusters.area!, selected: nil, covered: .zero,
                library: SlowLibrary(),
                events: .init(onLevel: { _ in }, onPick: { _ in }, onPickNothing: {}, onDrawn: { _ in })))
        screen.map.frame = CGRect(origin: .zero, size: size)
        screen.map.layoutIfNeeded()
        return screen
    }
}
