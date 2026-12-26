import Foundation
import Testing
import UIKit

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct MapModelTests {
    private let photos = PhotosByDay([.taken(day: 2, hour: 1), .taken(day: 1, hour: 1)])

    @Test func theChosenClusterFollowsTheZoom() async {
        let model = MapModel()
        await model.read(photos, from: PlacedLibrary())
        model.move(to: 20)
        model.select("1-1")
        #expect(model.selected?.photos.map(\.id) == ["1-1"])

        model.move(to: 3)
        #expect(model.selected?.photos.map(\.id) == ["2-1", "1-1"])
        #expect(model.selected?.cluster.cover == "2-1")
        model.move(to: 20)
        #expect(model.selected?.photos.map(\.id) == ["1-1"])
    }

    @Test func turningItOffForgetsEverything() async {
        let model = MapModel()
        await model.read(photos, from: PlacedLibrary())
        model.select("1-1")
        model.forget()
        #expect(model.clusters == nil)
        #expect(model.selected == nil)

        // 다시 켜면 다시 읽는다.
        await model.read(photos, from: PlacedLibrary())
        #expect(model.clusters?.photos.count == 2)
    }

    @Test func placesReadWhileTurningItOffAreThrownAway() async {
        let library = PlacedLibrary()
        let model = MapModel()
        let reading = Task { await model.read(photos, from: library) }
        library.whileReading = { reading.cancel() }
        await reading.value
        #expect(model.clusters == nil)
    }
}

/// 이틀의 사진이 100m 떨어져 있다.
private final class PlacedLibrary: PhotoLibrary {
    var whileReading: () -> Void = {}
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    func places() async -> [Photo.ID: Place] {
        whileReading()
        return ["2-1": Place(latitude: 10, longitude: 20)!, "1-1": Place(latitude: 10.001, longitude: 20)!]
    }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { [] }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func image(of _: Photo.ID, _: LargeImage) -> AsyncStream<ImageStep> { AsyncStream { $0.finish() } }
    func original(of _: Photo.ID) -> AsyncStream<FileStep> { AsyncStream { $0.finish() } }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for _: Photo.ID) async -> PhotoAbilities { PhotoAbilities() }
    func setFavorite(_: Bool, of _: Photo.ID) async -> Bool { true }
    func delete(_: Photo.ID) async -> DeleteResult { .deleted }
}
