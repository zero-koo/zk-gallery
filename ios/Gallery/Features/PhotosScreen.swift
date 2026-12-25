import SwiftUI

struct PhotosScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let photos: PhotosByDay?
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    @State private var seenMonth: Date?
    @State private var viewer: ViewerModel?
    @Namespace private var cellSpace
    @Environment(\.colorScheme) private var theme

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(title)
            // 기본값은 어두운 사진이 밑에 오면 라이트에서도 막대를 회색으로, 글을 흰색으로 바꾼다.
            .scrollEdgeEffectStyle(.hard, for: .top)
            .fullScreenCover(item: $viewer) { viewer in
                ViewerScreen(model: viewer, cellSpace: cellSpace, theme: theme)
                    #if DEBUG
                        .modifier(FakeCapture())
                    #endif
            }
            .onChange(of: photos) { if let photos { viewer?.update(to: photos.photos) } }
    }

    private var title: Text {
        guard let photos, !photos.photos.isEmpty, let seenMonth else { return Text(.photos) }
        let isThisYear = Calendar.current.isDate(seenMonth, equalTo: photos.today, toGranularity: .year)
        return Text(seenMonth, format: isThisYear ? .dateTime.month(.wide) : .dateTime.year().month(.wide))
    }

    @ViewBuilder private var content: some View {
        if let photos, !photos.photos.isEmpty {
            PhotoGrid(photos: photos, library: library, seenMonth: $seenMonth, opened: viewer?.seenID, cellSpace: cellSpace) {
                viewer = ViewerModel(photos: photos.photos, opened: $0, library: library)
            }
            .safeAreaBar(edge: .top) { if isPartial { pickedRow(photos.photos.count) } }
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
