import MapKit
import Testing

@testable import Gallery

struct PlaceClustersTests {
    private let world = MapArea(left: 0, top: 0, width: 1, height: 1)

    @Test func nearPhotosShareOnePinInTheMiddle() throws {
        let clusters = clusters([(10, 20.002), (10, 20), (40, 60)])
        let pins = clusters.clusters(in: world, level: 10).sorted { $0.count > $1.count }

        #expect(pins.map(\.count) == [2, 1])
        #expect(pins[0].cover == "0")
        #expect(abs(pins[0].spot.x - (180 + 20.001) / 360) < 1e-9)
        #expect(pins[1].spot == MapSpot(try #require(Place(latitude: 40, longitude: 60))))
        #expect(clusters.photos(with: "1", level: 10).map(\.id) == ["0", "1"])
    }

    @Test func everyLevelHoldsEveryPhotoOnceAndSplitsWholeClusters() {
        let clusters = clusters(cities(3000))
        for level in 0...PlaceClusters.lastLevel {
            let pins = clusters.clusters(in: world, level: level)
            #expect(pins.map(\.count).reduce(0, +) == 3000)
            #expect(Set(pins.map(\.cover)).count == pins.count)
            guard level > 0 else { continue }
            for pin in pins {
                let parents = Set(
                    clusters.photos(with: pin.cover, level: level).map { clusters.cluster(with: $0.id, level: level - 1)?.cover })
                #expect(parents.count == 1)
            }
        }
    }

    @Test func pinsOfALevelStandApart() {
        let pins = clusters(cities(3000)).clusters(in: world, level: 8)
        // 자리는 장수로 무게를 두어 옮기므로 80pt 보다 조금 가까워질 수 있다. 핀의 반지름보다 가까우면 안 된다.
        let near = 24 / (PlaceClusters.world * 256)
        for (index, one) in pins.enumerated() {
            #expect(!pins[(index + 1)...].contains { abs($0.spot.x - one.spot.x) < near && abs($0.spot.y - one.spot.y) < near })
        }
    }

    @Test func theDateLineDoesNotSplitThem() throws {
        let clusters = clusters([(-10, 179.999), (-10, -179.999), (-10, 170)])
        #expect(clusters.clusters(in: world, level: 8).map(\.count).sorted() == [1, 2])

        let area = try #require(clusters.area)
        #expect(abs(area.left - 350.0 / 360) < 1e-9)
        #expect(abs(area.width - 10.001 / 360) < 1e-9)
        let around = MapArea(left: 0.99, top: 0, width: 0.02, height: 1)
        #expect(clusters.clusters(in: around, level: 20).map(\.count) == [1, 1])
    }

    @Test func photosWithoutAPlaceAreLeftOut() {
        #expect(Place(latitude: 0, longitude: 0) == nil)
        #expect(Place(latitude: .nan, longitude: 1) == nil)
        let photos = [Photo.taken(day: 2, hour: 1), .taken(day: 1, hour: 1)]
        let clusters = PlaceClusters(photos, places: ["1-1": Place(latitude: 1, longitude: 2)!])
        #expect(clusters.photos.map(\.id) == ["1-1"])
        #expect(clusters.cluster(with: "2-1", level: 3) == nil)
        #expect(PlaceClusters(photos, places: [:]).area == nil)
    }

    /// 핀의 자리와 확대를 MapKit 의 것과 같이 셈한다.
    @Test(arguments: [(37.5, 127.0), (-33.9, 18.4), (71.2, -156.8)]) func spotsMatchMapKit(latitude: Double, longitude: Double) throws {
        let spot = MapSpot(try #require(Place(latitude: latitude, longitude: longitude)))
        let point = MKMapPoint(CLLocationCoordinate2D(latitude: latitude, longitude: longitude))
        #expect(abs(spot.x - point.x / MKMapSize.world.width) < 1e-7)
        #expect(abs(spot.y - point.y / MKMapSize.world.height) < 1e-7)
    }

    @Test func levelsFollowTheVisibleWidth() {
        #expect(PlaceClusters.level(mapWidth: 256, part: 1) == 0)
        #expect(PlaceClusters.level(mapWidth: 402, part: 402.0 / 256 / 1024) == 10)
        #expect(PlaceClusters.level(mapWidth: 402, part: 1e-12) == 20)
        #expect(PlaceClusters.level(mapWidth: 0, part: 1) == 0)
    }

    @Test func theChosenClusterIsFollowed() {
        let photos = photos(3)
        let places = [(10, 20.002), (10, 20), (40, 60)].map { Place(latitude: $0, longitude: $1) }
        func clusters(_ kept: Range<Int>) -> PlaceClusters {
            PlaceClusters(Array(photos[kept]), places: Dictionary(uniqueKeysWithValues: kept.map { ("\($0)", places[$0]!) }))
        }
        var finder = ClusterFinder(photo: "0")
        #expect(finder.find(in: clusters(0..<3), level: 0)?.cluster.count == 3)
        #expect(finder.find(in: clusters(0..<3), level: 20)?.photos.map(\.id) == ["0"])
        #expect(finder.find(in: clusters(0..<3), level: 10)?.photos.map(\.id) == ["0", "1"])
        // 고를 때 누른 사진이 없어졌다.
        #expect(finder.find(in: clusters(1..<3), level: 10)?.key == PlaceKey(photo: "1", level: 10))
        #expect(finder.find(in: clusters(2..<3), level: 10) == nil)
    }

    private func clusters(_ places: [(Double, Double)]) -> PlaceClusters {
        PlaceClusters(
            photos(places.count),
            places: Dictionary(uniqueKeysWithValues: places.enumerated().map { ("\($0)", Place(latitude: $1.0, longitude: $1.1)!) }))
    }

    private func photos(_ count: Int) -> [Photo] {
        (0..<count).map { Photo(id: "\($0)", taken: .distantPast, modified: nil, isFavorite: false, size: .zero) }
    }

    /// 다섯 도시에 몰려 있고 가끔 먼 곳에서 찍는다.
    private func cities(_ count: Int) -> [(Double, Double)] {
        var random = SeededNumbers()
        return (0..<count).map { index in
            let spread = index % 10 == 0 ? 40.0 : 0.2
            let city = Double(index % 5)
            return (city * 10 + .random(in: 0.01..<spread, using: &random), city * 20 + .random(in: 0..<spread, using: &random))
        }
    }
}

private struct SeededNumbers: RandomNumberGenerator {
    private var state: UInt64 = 1

    mutating func next() -> UInt64 {
        state = state &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return state ^ (state >> 32)
    }
}
