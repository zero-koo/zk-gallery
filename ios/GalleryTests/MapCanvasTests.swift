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
    }

    private final class Touch: UITouch {
        private let touched: UIView

        init(on view: UIView) { touched = view }

        override var view: UIView? { touched }
    }
}
