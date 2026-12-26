import SwiftUI

/// 되살릴 때 다시 보일 지도.
struct HeldMap: Codable, Equatable {
    var selected: PlaceKey?
    var spot: HeldSpot?
    /// 판에서 맨 앞에 보이는 사진.
    var panel: Photo.ID?
}

/// 찍은 곳으로 묶은 사진과 지도에서 고른 묶음. 켠 동안에만 있고 저장하지 않는다.
@Observable final class MapModel {
    /// 아직 읽지 않았으면 nil 이다.
    private(set) var clusters: PlaceClusters?
    /// 고른 묶음. 지도를 키우고 줄이면 고를 때 대표였던 사진이 든 묶음을 따라간다.
    private(set) var selected: FoundCluster?
    @ObservationIgnored private var finder: ClusterFinder?
    @ObservationIgnored private var level = 0
    @ObservationIgnored weak var onScreen: MapOnScreen?
    /// 되살린 자리. 지도를 만들 때 쓴다.
    @ObservationIgnored let restoredSpot: HeldSpot?
    /// [clusters] 를 만든 목록.
    @ObservationIgnored private var photos: PhotosByDay?

    /// 판에서 넘긴 자리.
    @ObservationIgnored let keptPanel: KeptPlace<Photo.ID>

    init(restored: HeldMap? = nil) {
        keptPanel = KeptPlace(restored: restored?.panel)
        restoredSpot = restored?.spot
        guard let selected = restored?.selected else { return }
        finder = ClusterFinder(photo: selected.photo)
        level = selected.level
    }

    var held: HeldMap {
        let restored = finder.map { PlaceKey(photo: $0.photo, level: level) }
        return HeldMap(selected: selected?.key ?? restored, spot: onScreen == nil ? restoredSpot : onScreen?.held, panel: keptPanel.held)
    }

    func read(_ photos: PhotosByDay, from library: any PhotoLibrary) async {
        guard photos != self.photos else { return }
        let clusters = await Self.clusters(of: photos, places: library.places())
        // 읽는 사이에 껐으면 버린다.
        guard !Task.isCancelled else { return }
        self.photos = photos
        self.clusters = clusters
        follow()
    }

    func forget() {
        clusters = nil
        photos = nil
        unselect()
    }

    func select(_ photo: Photo.ID) {
        finder = ClusterFinder(photo: photo)
        follow()
    }

    func unselect() {
        finder = nil
        if selected != nil { selected = nil }
    }

    func move(to level: Int) {
        guard level != self.level else { return }
        self.level = level
        follow()
    }

    private func follow() {
        guard let clusters, finder != nil else { return }
        let found = finder?.find(in: clusters, level: level)
        if found == nil { finder = nil }
        if selected != found { selected = found }
    }

    @concurrent private static func clusters(of photos: PhotosByDay, places: [Photo.ID: Place]) async -> PlaceClusters {
        PlaceClusters(photos.photos, places: places)
    }
}
