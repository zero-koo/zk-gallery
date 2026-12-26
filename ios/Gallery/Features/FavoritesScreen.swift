import SwiftUI

/// 별을 준 사진. 사진 앱의 즐겨찾기와 같다.
struct FavoritesScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let photos: PhotosByDay?
    let library: any PhotoLibrary
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void
    @State private var seenMonth: Date?

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? Text(.favorites))
            .navigationSubtitle(seenMonth.flatMap { photos?.name(ofMonth: $0) } ?? Text(verbatim: ""))
            .selectionBar(selection, canStart: photos?.photos.isEmpty == false)
            .navigationBarTitleDisplayMode(.inline)
            .scrollEdgeEffectStyle(.hard, for: .top)
    }

    @ViewBuilder private var content: some View {
        if let photos {
            if photos.photos.isEmpty {
                Guide(message: .noFavorites)
            } else {
                PhotoGrid(
                    photos: photos, library: library, selection: selection, seenMonth: $seenMonth, opened: opened,
                    cellSpace: cellSpace, keptPlace: keptPlace, onOpen: onOpen
                )
            }
        } else {
            Color(.surface)
        }
    }
}
