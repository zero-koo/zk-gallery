import Foundation
import Testing

@testable import Gallery

@Suite(.timeLimit(.minutes(1))) struct MapModelTests {
    private let photos = PhotosByDay([.taken(day: 2, hour: 1), .taken(day: 1, hour: 1)])

    @Test func theChosenClusterFollowsTheZoom() async {
        let model = MapModel()
        await model.read(photos, from: SlowLibrary.placed())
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
        await model.read(photos, from: SlowLibrary.placed())
        model.select("1-1")
        model.forget()
        #expect(model.clusters == nil)
        #expect(model.selected == nil)

        // 다시 켜면 다시 읽는다.
        await model.read(photos, from: SlowLibrary.placed())
        #expect(model.clusters?.photos.count == 2)
    }

    @Test func placesReadWhileTurningItOffAreThrownAway() async {
        let library = SlowLibrary.placed()
        let model = MapModel()
        let reading = Task { await model.read(photos, from: library) }
        library.whileReadingPlaces = { reading.cancel() }
        await reading.value
        #expect(model.clusters == nil)
    }
}

extension SlowLibrary {
    /// 이틀의 사진이 100m 떨어져 있다.
    fileprivate static func placed() -> SlowLibrary {
        let library = SlowLibrary()
        library.spots = ["2-1": Place(latitude: 10, longitude: 20)!, "1-1": Place(latitude: 10.001, longitude: 20)!]
        return library
    }
}
