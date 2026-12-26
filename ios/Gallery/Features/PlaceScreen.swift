import SwiftUI

/// 지도에서 고른 묶음의 격자.
struct PlaceScreen: View {
    let place: PlaceKey
    /// 찍은 곳을 끄면 nil 이다.
    let clusters: PlaceClusters?
    let library: any PhotoLibrary
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID, FoundCluster) -> Void
    @State private var finder: ClusterFinder?
    @State private var shown: (found: FoundCluster, days: PhotosByDay)?
    @State private var isEmpty = false
    @State private var seenMonth: Date?

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? Text(.photosTakenHere))
            .navigationSubtitle(month)
            .navigationBarTitleDisplayMode(.inline)
            .scrollEdgeEffectStyle(.hard, for: .top)
            .selectionBar(selection, canStart: shown != nil)
            .onChange(of: clusters.map(ObjectIdentifier.init), initial: true) { find() }
    }

    @ViewBuilder private var content: some View {
        if let shown {
            PhotoGrid(
                photos: shown.days, library: library, selection: selection, seenMonth: $seenMonth, opened: opened, cellSpace: cellSpace,
                keptPlace: keptPlace,
                onOpen: { onOpen($0, shown.found) })
        } else if isEmpty {
            Guide(message: .noPhotosLeft)
        } else {
            Color(.surface)
        }
    }

    private var month: Text {
        guard let seenMonth, let today = shown?.days.today else { return Text(verbatim: "") }
        let isThisYear = Calendar.current.isDate(seenMonth, equalTo: today, toGranularity: .year)
        return Text(seenMonth, format: isThisYear ? .dateTime.month(.wide) : .dateTime.year().month(.wide))
    }

    private func find() {
        guard let clusters else { return }
        var finder = finder ?? ClusterFinder(photo: place.photo)
        let found = finder.find(in: clusters, level: place.level)
        self.finder = finder
        isEmpty = found == nil
        shown = found.map { ($0, PhotosByDay($0.photos)) }
    }
}
