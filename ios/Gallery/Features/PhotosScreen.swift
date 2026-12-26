import SwiftUI

struct PhotosScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let photos: PhotosByDay?
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let onOpen: (Photo.ID) -> Void
    @State private var seenMonth: Date?

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(title)
            // 기본값은 어두운 사진이 밑에 오면 라이트에서도 막대를 회색으로, 글을 흰색으로 바꾼다.
            .scrollEdgeEffectStyle(.hard, for: .top)
            .toolbar {
                if selection.isOn {
                    ToolbarItem(placement: .topBarLeading) {
                        Button(action: selection.end) { Label(String(localized: .endSelection), systemImage: "xmark") }
                    }
                } else if photos?.photos.isEmpty == false {
                    ToolbarItem(placement: .topBarTrailing) { Button(action: selection.start) { Text(.select) } }
                }
            }
    }

    private var title: Text {
        if let chosen = selection.chosen { return Text(.selectedCount(chosen.count)) }
        guard let photos, !photos.photos.isEmpty, let seenMonth else { return Text(.photos) }
        let isThisYear = Calendar.current.isDate(seenMonth, equalTo: photos.today, toGranularity: .year)
        return Text(seenMonth, format: isThisYear ? .dateTime.month(.wide) : .dateTime.year().month(.wide))
    }

    @ViewBuilder private var content: some View {
        if let photos, !photos.photos.isEmpty {
            PhotoGrid(
                photos: photos, library: library, selection: selection, seenMonth: $seenMonth, opened: opened, cellSpace: cellSpace,
                onOpen: onOpen
            )
            .safeAreaBar(edge: .top) { if isPartial, !selection.isOn { pickedRow(photos.photos.count) } }
        } else if photos == nil {
            Color(.surface)
        } else if isPartial {
            Guide(message: .noPickedPhotos, action: .init(name: .pickPhotos, run: library.pickPhotos))
        } else {
            Guide(message: .noPhotos)
        }
    }

    private func pickedRow(_ count: Int) -> some View {
        HStack(spacing: 4) {
            Text(.pickedPhotos(count))
                .textRole(.bodyMedium)
                .foregroundStyle(.onSurfaceVariant)
            Button(action: library.pickPhotos) {
                Text(.changePickedPhotos)
                    .textRole(.labelLarge)
                    .frame(minWidth: 48, minHeight: 48, alignment: .leading)
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .foregroundStyle(.onSurface)
            .accessibilityLabel(Text(.changePickedPhotosSpoken))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
    }
}
