import MapKit
import SwiftUI

/// 지도에서 보던 자리. 찍은 곳을 담지 않으려고 가장 가까운 사진에서 떨어진 만큼으로 적는다.
nonisolated struct HeldSpot: Codable, Equatable {
    let photo: Photo.ID
    /// 그 사진에서 창의 가운데까지. pt 다.
    let x: Double
    let y: Double
    /// 온 세계의 너비. pt 다.
    let world: Double
    /// 고른 핀을 보이는 자리의 가운데에 두고 있었다.
    let isPicked: Bool
}

/// 애플 지도와 그 위의 핀. 이것을 두는 순간부터 애플과 연결된다.
struct MapCanvas: UIViewRepresentable {
    let model: MapModel
    let clusters: PlaceClusters
    /// 처음에 보일 영역. 넓어지면, 사용자가 지도를 움직이기 전까지는 다시 맞춘다.
    let start: MapArea
    let selected: FoundCluster?
    /// 메뉴와 판이 가리는 둘레. 애플의 로고가 이만큼 비켜선다.
    let covered: UIEdgeInsets
    let library: any PhotoLibrary
    let events: Events

    struct Events {
        let onLevel: (Int) -> Void
        let onPick: (Photo.ID) -> Void
        let onPickNothing: () -> Void
        /// 지도의 그림을 받았는지. 인터넷이 없으면 얼마 뒤에 거짓이 온다.
        let onDrawn: (Bool) -> Void
    }

    func makeCoordinator() -> MapOnScreen { MapOnScreen(self) }

    func makeUIView(context: Context) -> MKMapView {
        model.onScreen = context.coordinator
        return context.coordinator.map
    }

    func updateUIView(_: MKMapView, context: Context) { context.coordinator.update(to: self) }

    static func dismantleUIView(_: MKMapView, coordinator: MapOnScreen) { coordinator.stop() }
}

final class MapOnScreen: NSObject, MKMapViewDelegate, UIGestureRecognizerDelegate {
    let map = LaidMapView()
    private let pins: PinBoard
    private var now: MapCanvas
    private var aim = Aim.everywhere
    private var restored: HeldSpot?
    private var slow: Task<Void, Never>?
    private(set) lazy var nothingTap = UITapGestureRecognizer(target: self, action: #selector(pickedNothing))
    /// 지금 손이 핀을 골랐는지. MapKit 은 핀에서 조금 벗어난 누름도 핀을 고른 것으로 본다.
    private var touchPickedPin = false

    /// 메뉴와 판이 바뀌어도 보이는 곳의 가운데에 둘 것.
    private enum Aim: Equatable {
        /// 아직 사용자가 움직이지 않았다. 모든 핀을 보인다.
        case everywhere
        /// 방금 고른 핀. 판이 열려 보이는 자리가 줄거나, 확대가 바뀌던 중이라 묶음이 나뉘고 합쳐지면 그 가운데로 옮긴다.
        case picked
        /// 사용자가 지도를 움직였다. 보던 자리를 그대로 둔다.
        case free
    }

    /// 핀을 더 찾아 둘 화면 밖의 둘레. 핀 하나의 높이다.
    private static let around: CGFloat = 120
    /// 처음 보일 때 핀과 화면 끝 사이.
    private static let startMargin: CGFloat = 64
    /// 핀은 가리키는 곳의 위로 선다. 맨 위의 핀이 이름표에 가리지 않게 더 비운다.
    private static let pinRise: CGFloat = 56
    /// 한곳에서만 찍었어도 이보다 가까이에서 시작하지 않는다. 동네가 보이는 크기다.
    private static let startLevel = 15
    /// 이만큼 기다려도 지도의 그림을 다 받지 못하면 알린다.
    private static let slowSeconds = 6

    init(_ canvas: MapCanvas) {
        now = canvas
        restored = canvas.model.restoredSpot
        pins = PinBoard(map: map, library: canvas.library)
        super.init()
        let look = MKStandardMapConfiguration(elevationStyle: .flat, emphasisStyle: .muted)
        look.pointOfInterestFilter = .excludingAll
        map.preferredConfiguration = look
        // 핀은 늘 아래를 가리키고, 보이는 영역은 늘 네모다.
        map.isRotateEnabled = false
        map.isPitchEnabled = false
        map.insetsLayoutMarginsFromSafeArea = false
        map.layoutMargins = canvas.covered
        map.delegate = self
        map.onResize = { [weak self] in self?.settle(animated: false) }
        listen()
    }

    func update(to canvas: MapCanvas) {
        let old = now
        now = canvas
        if canvas.selected == nil, aim == .picked { aim = .free }
        if old.covered != canvas.covered || old.start != canvas.start {
            // 여백을 바꾸면 MapKit 이 보던 곳을 남은 자리의 가운데로 옮긴다.
            let seen = map.wholeRect
            map.layoutMargins = canvas.covered
            map.show(seen, animated: false)
            settle(animated: true)
        } else if aim == .picked, old.selected?.cluster.spot != canvas.selected?.cluster.spot {
            centerSelected(animated: true)
        }
        showPins()
    }

    func stop() {
        slow?.cancel()
        map.delegate = nil
    }

    // MARK: 보이는 자리

    private func settle(animated: Bool) {
        guard map.bounds.width > 0 else { return }
        if let restored {
            self.restored = nil
            show(restored)
        }
        switch aim {
        case .everywhere: showAll()
        case .picked: centerSelected(animated: animated)
        case .free: break
        }
        showPins()
    }

    /// 지금 보고 있는 자리. 사용자가 움직이지 않았으면 nil 이고, 되살려도 모든 핀을 보인다.
    var held: HeldSpot? {
        if let restored { return restored }
        guard aim != .everywhere, map.bounds.width > 0 else { return nil }
        let rect = map.wholeRect
        let size = MKMapSize.world.width
        let middle = MapSpot(x: rect.midX / size, y: rect.midY / size)
        guard let near = now.clusters.nearest(to: middle) else { return nil }
        let world = map.bounds.width * size / rect.width
        return HeldSpot(
            photo: near.photo, x: near.spot.across(to: middle) * world, y: (middle.y - near.spot.y) * world, world: world,
            isPicked: aim == .picked)
    }

    /// 그 사진이 없어졌으면 모든 핀을 보인다.
    private func show(_ held: HeldSpot) {
        guard let spot = now.clusters.cluster(with: held.photo, level: PlaceClusters.lastLevel)?.spot else { return }
        let scale = MKMapSize.world.width / held.world
        let middle = spot.point
        let (width, height) = (map.bounds.width * scale, map.bounds.height * scale)
        map.show(
            MKMapRect(x: middle.x + held.x * scale - width / 2, y: middle.y + held.y * scale - height / 2, width: width, height: height),
            animated: false)
        aim = held.isPicked && now.selected != nil ? .picked : .free
    }

    private func showAll() {
        var room = map.open
        room.origin.y += Self.pinRise
        room.size.height -= Self.pinRise
        let margin = max(min(Self.startMargin, min(room.width, room.height) / 4), 0)
        room = room.insetBy(dx: margin, dy: margin)
        guard room.width > 0, room.height > 0 else { return }
        let nearest = 1 / (PlaceClusters.world * Double(1 << Self.startLevel))
        // 1pt 에 담을 세계의 너비.
        let scale = max(now.start.width / room.width, now.start.height / room.height, nearest) * MKMapSize.world.width
        let middle = MapSpot(x: now.start.left + now.start.width / 2, y: now.start.top + now.start.height / 2).point
        let rect = MKMapRect(
            x: middle.x - room.midX * scale, y: middle.y - room.midY * scale,
            width: map.bounds.width * scale, height: map.bounds.height * scale)
        map.show(rect, animated: false)
        // 애플 지도는 온 세계가 보일 만큼 줄지 않는다. 다 보일 수 없으면 가장 많이 찍은 곳을 보인다.
        if map.wholeRect.width < rect.width * 0.9 {
            let all = now.clusters.clusters(in: now.start, level: level)
            if let most = all.max(by: { $0.count < $1.count }) { center(most.spot, animated: false) }
        }
    }

    private func centerSelected(animated: Bool) {
        if let selected = now.selected { center(selected.cluster.spot, animated: animated) }
    }

    private func center(_ spot: MapSpot, animated: Bool) {
        let at = map.convert(spot.coordinate, toPointTo: map)
        var rect = map.wholeRect
        let scale = rect.width / map.bounds.width
        rect.origin.x += (at.x - map.open.midX) * scale
        rect.origin.y += (at.y - map.open.midY) * scale
        map.show(rect, animated: animated && !UIAccessibility.isReduceMotionEnabled)
    }

    private var level: Int {
        PlaceClusters.level(mapWidth: map.bounds.width, part: map.wholeRect.width / MKMapSize.world.width)
    }

    private func showPins() {
        guard map.bounds.width > 0 else { return }
        let rect = map.wholeRect
        let scale = rect.width / map.bounds.width
        let seen = rect.insetBy(dx: -Self.around * scale, dy: -Self.around * scale)
        let world = MKMapSize.world.width
        let area = MapArea(left: seen.minX / world, top: seen.minY / world, width: seen.width / world, height: seen.height / world)
        pins.show(now.clusters, in: area, level: level, chosen: now.selected?.cluster.cover)
        now.events.onLevel(level)
    }

    // MARK: 손짓

    private func listen() {
        let doubleTap = UITapGestureRecognizer(target: self, action: #selector(movedByHand))
        doubleTap.numberOfTapsRequired = 2
        nothingTap.require(toFail: doubleTap)
        let twoFingerTap = UITapGestureRecognizer(target: self, action: #selector(movedByHand))
        twoFingerTap.numberOfTouchesRequired = 2
        let pan = UIPanGestureRecognizer(target: self, action: #selector(movedByHand))
        let pinch = UIPinchGestureRecognizer(target: self, action: #selector(movedByHand))
        for gesture in [nothingTap, doubleTap, twoFingerTap, pan, pinch] {
            gesture.delegate = self
            map.addGestureRecognizer(gesture)
        }
    }

    @objc private func movedByHand() { aim = .free }

    /// 지도의 빈 곳을 눌렀다. 두 번 누르기가 아닌 것을 안 뒤에 와서, 같은 손이 고른 핀보다 늦을 때가 있다.
    @objc func pickedNothing() {
        if !touchPickedPin { now.events.onPickNothing() }
    }

    /// 핀 위인지는 손이 닿을 때 본다. 늦게 보면 고른 핀이 이미 커지거나 옮겨 가 있다.
    /// 핀 위의 손가락도 받는다. 받지 않으면 핀과 빈 곳을 함께 누른 두 손가락이 빈 곳을 누른 한 손가락으로 보인다.
    func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldReceive touch: UITouch) -> Bool {
        if gesture == nothingTap {
            touchPickedPin = sequence(first: touch.view, next: { $0?.superview }).contains { $0 is PinView }
        }
        return true
    }

    func gestureRecognizer(_: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith _: UIGestureRecognizer) -> Bool { true }

    // MARK: MKMapViewDelegate

    func mapViewDidChangeVisibleRegion(_: MKMapView) { showPins() }

    func mapView(_: MKMapView, viewFor annotation: any MKAnnotation) -> MKAnnotationView? {
        (annotation as? Pin).map(pins.view(for:))
    }

    func mapView(_ map: MKMapView, didSelect annotation: any MKAnnotation) {
        touchPickedPin = true
        // 고른 것은 앱이 기억한다. 남겨 두면 같은 핀을 다시 눌러도 오지 않는다.
        map.deselectAnnotation(annotation, animated: false)
        guard let pin = annotation as? Pin else { return }
        aim = .picked
        now.events.onPick(pin.cluster.cover)
        // 이미 고른 핀이면 가리는 자리도 고른 묶음도 바뀌지 않는다.
        if now.selected?.cluster == pin.cluster { centerSelected(animated: true) }
    }

    func mapViewWillStartLoadingMap(_: MKMapView) { waitForDrawing() }

    func mapViewDidFailLoadingMap(_: MKMapView, withError _: any Error) { waitForDrawing() }

    /// 받지 못해도 `mapViewDidFinishLoadingMap` 은 온다. 빈 채로 그린 것은 여기에서만 안다.
    func mapViewDidFinishRenderingMap(_: MKMapView, fullyRendered: Bool) {
        guard fullyRendered, !isOffline else { return waitForDrawing() }
        slow?.cancel()
        slow = nil
        now.events.onDrawn(true)
    }

    private func waitForDrawing() {
        guard slow == nil else { return }
        slow = Task { [weak self] in
            try? await Task.sleep(for: .seconds(Self.slowSeconds))
            if !Task.isCancelled { self?.now.events.onDrawn(false) }
        }
    }

    /// `-fakeMapOffline YES` 면 지도를 끝내 받지 못한 것으로 본다.
    private var isOffline: Bool {
        #if DEBUG
            UserDefaults.standard.bool(forKey: "fakeMapOffline")
        #else
            false
        #endif
    }
}

/// 크기가 정해지거나 바뀐 때를 알린다.
final class LaidMapView: MKMapView {
    var onResize: () -> Void = {}
    private var laid = CGSize.zero

    /// 화면 전체에 보이는 영역. `visibleMapRect` 는 읽을 때도 정할 때도 여백 안의 영역이다.
    var wholeRect: MKMapRect {
        let scale = open.width > 0 ? visibleMapRect.width / open.width : 0
        return MKMapRect(
            x: visibleMapRect.minX - open.minX * scale, y: visibleMapRect.minY - open.minY * scale,
            width: bounds.width * scale, height: bounds.height * scale)
    }

    func show(_ rect: MKMapRect, animated: Bool) {
        guard open.width > 0, open.height > 0 else { return }
        let scale = rect.width / bounds.width
        let inside = MKMapRect(
            x: rect.minX + open.minX * scale, y: rect.minY + open.minY * scale, width: open.width * scale, height: open.height * scale)
        setVisibleMapRect(inside, animated: animated)
    }

    /// 여백 안쪽. 메뉴와 판에 가리지 않는 곳이다.
    var open: CGRect { bounds.inset(by: layoutMargins) }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard bounds.size != laid else { return }
        laid = bounds.size
        onResize()
    }
}
