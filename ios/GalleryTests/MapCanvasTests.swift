import MapKit
import Testing

@testable import Gallery

/// 앱이 멈추면 지도의 빈 곳을 누른 것이 같은 손이 고른 핀보다 늦게 온다. 그때 판이 저절로 닫히지 않는다.
@MainActor struct MapCanvasTests {
    private let clusters = PlaceClusters([.taken(day: 1, hour: 1)], places: ["1-1": Place(latitude: 30, longitude: 50)!])

    @Test func aTouchByAPinDoesNotPickNothingAfterThePin() throws {
        let heard = Heard()
        let screen = screen(heard)
        let cluster = try #require(clusters.cluster(with: "1-1", level: PlaceClusters.lastLevel))
        touch(screen.map, of: screen)
        screen.mapView(screen.map, didSelect: Pin(cluster, at: cluster.spot.coordinate))
        screen.pickedNothing()
        #expect(heard.picked == ["1-1"])
        #expect(heard.nothing == 0)

        touch(screen.map, of: screen)
        screen.pickedNothing()
        #expect(heard.nothing == 1)
    }

    @Test func aTouchOnAPinDoesNotPickNothing() {
        let heard = Heard()
        let screen = screen(heard)
        let pin = PinView(annotation: nil, reuseIdentifier: nil)
        let inside = UIView()
        pin.addSubview(inside)
        touch(inside, of: screen)
        screen.pickedNothing()
        #expect(heard.nothing == 0)
    }

    /// 핀 위의 손가락을 빼고 세면 두 손가락이 한 손가락으로 보여 판이 닫힌다.
    @Test func aFingerOnAPinIsCounted() {
        let screen = screen(Heard())
        #expect(touch(PinView(annotation: nil, reuseIdentifier: nil), of: screen))
        #expect(touch(screen.map, of: screen))
    }

    /// 확대가 움직이는 도중에 핀을 누르면, 고른 뒤에 묶음이 나뉘고 합쳐져 자리가 바뀐다.
    @Test func aPickedClusterThatSplitsComesToTheMiddle() async throws {
        let clusters = PlaceClusters(
            [.taken(day: 1, hour: 2), .taken(day: 1, hour: 1)],
            places: ["1-1": Place(latitude: 30, longitude: 50)!, "1-2": Place(latitude: 30, longitude: 50.02)!])
        let merged = try #require(clusters.cluster(with: "1-2", level: 12))
        let split = try #require(clusters.cluster(with: "1-2", level: 13))
        #expect(merged.count == 2 && split.count == 1)
        let spot = HeldSpot(photo: "1-1", x: 0, y: 0, world: PlaceClusters.world * Double(1 << 13), isPicked: false)
        let heard = Heard()
        func canvas(selected: FoundCluster?) -> MapCanvas {
            MapCanvas(
                model: MapModel(restored: HeldMap(spot: spot)), clusters: clusters, start: clusters.area!, selected: selected,
                covered: .zero, library: SlowLibrary(),
                events: .init(onLevel: { heard.levels.insert($0) }, onPick: { _ in }, onPickNothing: {}, onDrawn: { _ in }))
        }
        func found(_ cluster: PlaceCluster, level: Int) -> FoundCluster {
            FoundCluster(key: PlaceKey(photo: "1-2", level: level), cluster: cluster, photos: [])
        }
        let screen = MapOnScreen(canvas(selected: nil))
        screen.map.frame = CGRect(x: 0, y: 0, width: 400, height: 800)
        screen.map.layoutIfNeeded()

        heard.levels = []
        screen.mapView(screen.map, didSelect: Pin(merged, at: merged.spot.coordinate))
        screen.update(to: canvas(selected: found(merged, level: 12)))
        screen.update(to: canvas(selected: found(split, level: 13)))

        func offset() -> CGFloat { abs(screen.map.convert(split.spot.coordinate, toPointTo: screen.map).x - 200) }
        for _ in 0..<50 where offset() > 2 { try await Task.sleep(for: .milliseconds(100)) }
        #expect(offset() <= 2)
        #expect(heard.levels == [13], "옮기는 동안 묶음이 합쳐졌다 나뉜다")
    }

    @discardableResult private func touch(_ view: UIView, of screen: MapOnScreen) -> Bool {
        screen.gestureRecognizer(screen.nothingTap, shouldReceive: Touch(on: view))
    }

    private func screen(_ heard: Heard) -> MapOnScreen {
        MapOnScreen(
            MapCanvas(
                model: MapModel(), clusters: clusters, start: clusters.area!, selected: nil, covered: .zero, library: SlowLibrary(),
                events: .init(
                    onLevel: { _ in }, onPick: { heard.picked.append($0) }, onPickNothing: { heard.nothing += 1 }, onDrawn: { _ in })))
    }

    private final class Heard {
        var picked: [Photo.ID] = []
        var nothing = 0
        var levels: Set<Int> = []
    }

    private final class Touch: UITouch {
        private let touched: UIView

        init(on view: UIView) { touched = view }

        override var view: UIView? { touched }
    }
}
