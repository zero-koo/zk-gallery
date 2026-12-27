import Foundation

/// 사진에 적힌 찍은 곳.
nonisolated struct Place: Equatable, Sendable {
    let latitude: Double
    let longitude: Double

    /// 위도와 경도가 모두 0 인 것은 카메라가 자리를 잡지 못했을 때 적는 값이다.
    init?(latitude: Double, longitude: Double) {
        guard latitude != 0 || longitude != 0, abs(latitude) <= 90, abs(longitude) <= 180 else { return nil }
        self.latitude = latitude
        self.longitude = longitude
    }
}

/// 온 세계를 1x1 로 편 메르카토르 지도에서의 자리. 왼쪽 위가 0 이다.
nonisolated struct MapSpot: Equatable, Sendable {
    let x: Double
    let y: Double

    init(x: Double, y: Double) {
        self.x = x
        self.y = y
    }

    /// 극지방은 끝없이 늘어나므로 위도 85도쯤에서 자른다.
    init(_ place: Place) {
        let sine = sin(place.latitude * .pi / 180)
        x = turned((place.longitude + 180) / 360)
        y = min(max(0.5 - log((1 + sine) / (1 - sine)) / (4 * .pi), 0), 1)
    }
}

extension MapSpot {
    /// [spot] 까지 가로로 간 거리. 날짜 변경선을 넘는 쪽이 가까우면 그쪽으로 잰다.
    nonisolated func across(to spot: MapSpot) -> Double {
        let gap = spot.x - x
        return gap - (gap + 0.5).rounded(.down)
    }

    nonisolated func distance(to spot: MapSpot) -> Double { hypot(across(to: spot), spot.y - y) }
}

/// 지도의 네모난 영역. 날짜 변경선을 걸치면 [left] 와 [width] 를 더한 것이 1 을 넘는다.
nonisolated struct MapArea: Equatable, Sendable {
    var left: Double
    var top: Double
    var width: Double
    var height: Double

    func contains(_ spot: MapSpot) -> Bool {
        turned(spot.x - left) <= width && spot.y >= top && spot.y <= top + height
    }
}

/// 지도의 왼쪽 끝과 오른쪽 끝은 이어져 있다. 0 이상 1 미만으로 돌려놓는다.
private nonisolated func turned(_ x: Double) -> Double { x - x.rounded(.down) }

/// 지도 위의 핀 하나. [cover] 는 묶음에서 가장 최근에 찍은 사진이고, 같은 단계의 다른 묶음에는 없다.
nonisolated struct PlaceCluster: Equatable, Sendable {
    let spot: MapSpot
    let count: Int
    let cover: Photo.ID
}

/// 찍은 곳이 가까운 사진끼리 묶은 것. 지도를 키우는 단계마다 하나씩 미리 묶어 두어, 지도를 움직일 때는 찾기만 한다.
/// 높은 단계의 묶음을 합쳐 낮은 단계를 만들므로, 지도를 줄이면 묶음이 통째로 합쳐지고 키우면 그대로 나뉜다.
nonisolated final class PlaceClusters: Sendable {
    /// 지도를 더 키워도 이 단계의 묶음을 쓴다. 이 단계에서는 10m 안의 사진이 한 묶음이다.
    static let lastLevel = 20
    /// 확대가 0 일 때 온 세계의 너비(pt). 확대가 1 커지면 두 배가 된다.
    static let world = 256.0
    /// 이만큼 떨어져야 다른 묶음이다. 핀의 너비와 비슷해 핀이 거의 겹치지 않는다.
    private static let pinDistance = 80.0

    /// 찍은 곳이 있는 사진. 최근에 찍은 것부터다.
    let photos: [Photo]
    private let placeOf: [Photo.ID: Int]
    /// 자리는 단계의 번호다.
    private let levels: [Level]

    /// [photos] 는 최근에 찍은 것부터다. 2만 장에 40ms 쯤이라 프레임을 넘긴다. 화면 스레드에서 만들지 않는다.
    init(_ photos: [Photo], places: [Photo.ID: Place]) {
        let placed = photos.compactMap { photo in places[photo.id].map { (photo, MapSpot($0)) } }
        self.photos = placed.map(\.0)
        placeOf = Dictionary(uniqueKeysWithValues: self.photos.enumerated().map { ($1.id, $0) })
        var level = Level(placed.map(\.1))
        var levels: [Level] = []
        for number in (0...Self.lastLevel).reversed() {
            level = level.merged(radius: Self.pinDistance / (Self.world * Double(1 << number)))
            levels.append(level)
        }
        self.levels = levels.reversed()
    }

    /// 확대는 [mapWidth] pt 의 지도에 온 세계의 [part] 만큼이 보이는 것이다.
    /// MapKit 이 지도를 옮기는 동안 너비가 조금씩 흔들린다. 여유가 없으면 단계의 경계에서 묶음이 합쳐졌다 나뉘기를 되풀이한다.
    static func level(mapWidth: Double, part: Double) -> Int {
        guard mapWidth > 0, part > 0 else { return 0 }
        return Int(min(max((log2(mapWidth / (world * part)) + 0.001).rounded(.down), 0), Double(lastLevel)))
    }

    func clusters(in area: MapArea, level: Int) -> [PlaceCluster] {
        let level = levels[level]
        return level.spots.indices.filter { area.contains(level.spots[$0]) }.map { cluster($0, in: level) }
    }

    /// 그 사진이 든 묶음. 없는 사진이면 nil 이다.
    func cluster(with photo: Photo.ID, level: Int) -> PlaceCluster? {
        placeOf[photo].map { cluster(levels[level].clusterOf[$0], in: levels[level]) }
    }

    /// 그 자리에서 가장 가까운 사진. 가장 큰 단계의 묶음에서 찾는다.
    func nearest(to spot: MapSpot) -> (photo: Photo.ID, spot: MapSpot)? {
        let level = levels[Self.lastLevel]
        let near = level.spots.indices.min { level.spots[$0].distance(to: spot) < level.spots[$1].distance(to: spot) }
        return near.map { (photos[level.covers[$0]].id, level.spots[$0]) }
    }

    /// 그 사진과 한 묶음인 사진. 최근에 찍은 것부터다.
    func photos(with photo: Photo.ID, level: Int) -> [Photo] {
        guard let place = placeOf[photo] else { return [] }
        let clusterOf = levels[level].clusterOf
        let number = clusterOf[place]
        return photos.indices.filter { clusterOf[$0] == number }.map { photos[$0] }
    }

    /// 모든 사진이 드는 가장 좁은 영역. 사진이 없으면 nil 이다.
    var area: MapArea? {
        let spots = levels[Self.lastLevel].spots
        let across = spots.map(\.x).sorted()
        guard let first = across.first, let last = across.last else { return nil }
        // 사진이 없는 가장 넓은 틈의 건너편이다.
        var (left, width) = (first, last - first)
        for (one, next) in zip(across, across.dropFirst()) where 1 - (next - one) < width {
            (left, width) = (next, 1 - (next - one))
        }
        let down = spots.map(\.y)
        let top = down.min() ?? 0
        return MapArea(left: left, top: top, width: width, height: (down.max() ?? 0) - top)
    }

    private func cluster(_ number: Int, in level: Level) -> PlaceCluster {
        PlaceCluster(spot: level.spots[number], count: level.counts[number], cover: photos[level.covers[number]].id)
    }
}

/// 한 단계의 묶음. [clusterOf] 는 사진마다 든 묶음의 번호다.
private nonisolated struct Level: Sendable {
    var spots: [MapSpot]
    var counts: [Int]
    /// 대표 사진의 자리.
    var covers: [Int]
    var clusterOf: [Int]

    init(_ photos: [MapSpot]) {
        spots = photos
        counts = Array(repeating: 1, count: photos.count)
        covers = Array(photos.indices)
        clusterOf = Array(photos.indices)
    }

    /// 장수가 많은 묶음부터, [radius] 안에 있는 것을 하나로 합친다. 합친 것의 자리는 장수로 무게를 둔 가운데다.
    func merged(radius: Double) -> Level {
        let cells = Cells(spots, across: Int(1 / radius))
        var into = Array(repeating: -1, count: spots.count)
        var new = Level([])
        for center in spots.indices.sorted(by: { (counts[$1], $0) < (counts[$0], $1) }) where into[center] < 0 {
            let middle = spots[center]
            var (sumX, sumY, total, newest) = (0.0, 0.0, 0, Int.max)
            cells.forEachNear(middle) { index in
                guard into[index] < 0 else { return }
                let gap = spots[index].x - middle.x
                let offX = gap - (gap + 0.5).rounded(.down)
                let offY = spots[index].y - middle.y
                guard offX * offX + offY * offY <= radius * radius else { return }
                into[index] = new.spots.count
                sumX += offX * Double(counts[index])
                sumY += offY * Double(counts[index])
                total += counts[index]
                newest = min(newest, covers[index])
            }
            new.spots.append(MapSpot(x: turned(middle.x + sumX / Double(total)), y: middle.y + sumY / Double(total)))
            new.counts.append(total)
            new.covers.append(newest)
        }
        if new.spots.count == spots.count { return self }
        new.clusterOf = clusterOf.map { into[$0] }
        return new
    }
}

/// 온 지도를 [across] x [across] 칸으로 나눠 칸마다 든 묶음을 이어 둔 것. 가까운 묶음을 이웃한 칸에서만 찾는다.
private nonisolated struct Cells {
    private let across: Int
    private var first: [Int: Int]
    /// 같은 칸의 다음 묶음. 없으면 -1 이다.
    private var next: [Int]

    init(_ spots: [MapSpot], across: Int) {
        self.across = across
        first = Dictionary(minimumCapacity: spots.count)
        next = Array(repeating: -1, count: spots.count)
        for (index, spot) in spots.enumerated() {
            next[index] = first.updateValue(index, forKey: cell(of: spot.x) * across + cell(of: spot.y)) ?? -1
        }
    }

    private func cell(of at: Double) -> Int { min(max(Int(at * Double(across)), 0), across - 1) }

    /// 그 자리의 칸과 둘레의 여덟 칸에 든 묶음.
    func forEachNear(_ spot: MapSpot, _ body: (Int) -> Void) {
        let (column, row) = (cell(of: spot.x), cell(of: spot.y))
        for near in column - 1...column + 1 {
            for row in max(row - 1, 0)...min(row + 1, across - 1) {
                var index = first[(near + across) % across * across + row] ?? -1
                while index >= 0 {
                    body(index)
                    index = next[index]
                }
            }
        }
    }
}

/// 지도에서 고른 묶음. 그 [level] 에서 [photo] 가 든 묶음이다.
nonisolated struct PlaceKey: Codable, Hashable, Sendable {
    let photo: Photo.ID
    let level: Int
}

/// 고른 묶음을 지도의 단계나 사진이 바뀐 뒤에도 찾는다. 고를 때의 사진이 없어지면 같은 묶음에 있던 다른 사진으로 찾는다.
nonisolated struct ClusterFinder {
    private(set) var photo: Photo.ID
    private var together: [Photo] = []

    init(photo: Photo.ID) { self.photo = photo }

    mutating func find(in clusters: PlaceClusters, level: Int) -> FoundCluster? {
        for candidate in [photo] + together.lazy.map(\.id) {
            guard let cluster = clusters.cluster(with: candidate, level: level) else { continue }
            photo = candidate
            together = clusters.photos(with: candidate, level: level)
            return FoundCluster(key: PlaceKey(photo: candidate, level: level), cluster: cluster, photos: together)
        }
        return nil
    }
}

nonisolated struct FoundCluster: Equatable, Sendable {
    let key: PlaceKey
    let cluster: PlaceCluster
    let photos: [Photo]
}
