import MapKit

/// 지도 위의 핀. 묶음이 나뉘면 앞의 핀이 있던 자리에서 퍼지고, 합쳐지면 새 핀의 자리로 모인 뒤 사라진다.
/// 대표 사진은 한 단계에서 한 묶음에만 있으므로, 대표 사진이 같으면 같은 핀으로 보고 옮긴다.
final class PinBoard {
    private let map: MKMapView
    private let library: any PhotoLibrary
    private var shown: [Photo.ID: Pin] = [:]
    private var clusters: PlaceClusters?
    private var level = 0
    /// 핀이 나뉘고 합쳐질 때마다 회색으로 깜박이지 않게 그림을 잠시 둔다.
    private let pictures = NSCache<NSString, UIImage>()

    init(map: MKMapView, library: any PhotoLibrary) {
        self.map = map
        self.library = library
        pictures.countLimit = 100
        map.register(PinView.self, forAnnotationViewWithReuseIdentifier: MKMapViewDefaultAnnotationViewReuseIdentifier)
    }

    func show(_ clusters: PlaceClusters, in area: MapArea, level: Int, chosen: Photo.ID?) {
        let isNew = clusters !== self.clusters
        let before = level != self.level ? self.clusters : nil
        let old = shown
        let wanted = clusters.clusters(in: area, level: level)
        var moves: [(pin: Pin, to: CLLocationCoordinate2D)] = []
        var added: [Pin] = []

        shown = [:]
        for cluster in wanted {
            let place = cluster.spot.coordinate
            let isChosen = cluster.cover == chosen
            if let pin = old[cluster.cover] {
                shown[cluster.cover] = pin
                if pin.cluster.spot != cluster.spot { moves.append((pin, place)) }
                guard isNew || pin.cluster != cluster || pin.isChosen != isChosen else { continue }
                pin.cluster = cluster
                pin.isChosen = isChosen
                if let view = map.view(for: pin) as? PinView {
                    view.show(pin)
                    if isNew { load(pin, on: view) }
                }
            } else {
                let from = before?.cluster(with: cluster.cover, level: self.level).flatMap { old[$0.cover] }
                let pin = Pin(cluster, at: from?.coordinate ?? place)
                pin.isChosen = isChosen
                shown[cluster.cover] = pin
                added.append(pin)
                if from != nil { moves.append((pin, place)) }
            }
        }
        var gone: [Pin] = []
        var leaving: [Pin] = []
        for (id, pin) in old where shown[id] == nil {
            if before != nil, let into = clusters.cluster(with: id, level: level) {
                leaving.append(pin)
                moves.append((pin, into.spot.coordinate))
            } else {
                gone.append(pin)
            }
        }
        if isNew { pictures.removeAllObjects() }
        self.clusters = clusters
        self.level = level
        if !gone.isEmpty { map.removeAnnotations(gone) }
        if !added.isEmpty { map.addAnnotations(added) }
        guard !moves.isEmpty else { return }
        UIView.animate(withDuration: UIAccessibility.isReduceMotionEnabled ? 0 : 0.22) {
            for move in moves { move.pin.coordinate = move.to }
        } completion: { [map] _ in
            if !leaving.isEmpty { map.removeAnnotations(leaving) }
        }
    }

    func view(for pin: Pin) -> MKAnnotationView {
        let view = map.dequeueReusableAnnotationView(withIdentifier: MKMapViewDefaultAnnotationViewReuseIdentifier, for: pin)
        guard let view = view as? PinView else { return view }
        view.show(pin)
        if let picture = pictures.object(forKey: pin.cluster.cover as NSString) {
            view.wear(picture)
        } else {
            load(pin, on: view)
        }
        return view
    }

    private func load(_ pin: Pin, on view: PinView) {
        let cover = pin.cluster.cover
        let side = Int(PinView.largest * map.traitCollection.displayScale)
        view.load(library.thumbnails(of: cover, side: side)) { [pictures] in pictures.setObject($0, forKey: cover as NSString) }
    }
}

extension MapSpot {
    var point: MKMapPoint { MKMapPoint(x: x * MKMapSize.world.width, y: y * MKMapSize.world.height) }
    var coordinate: CLLocationCoordinate2D { point.coordinate }
}
