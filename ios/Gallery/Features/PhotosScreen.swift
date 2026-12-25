import SwiftUI

struct PhotosScreen: View {
    /// 일부 허용에서 고른 사진의 수. 전체 허용이면 nil 이다.
    let picked: Int?
    let onPick: () -> Void

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(Text(.photos))
    }

    @ViewBuilder private var content: some View {
        if picked == 0 {
            Guide(message: .noPickedPhotos, action: .init(name: .pickPhotos, run: onPick))
        } else {
            ScrollView {
                if let picked { pickedRow(picked) }
                #if DEBUG
                    SamplePhotos()
                #endif
            }
        }
    }

    private func pickedRow(_ count: Int) -> some View {
        HStack(spacing: 4) {
            Text(.pickedPhotos(count))
                .textRole(.bodyMedium)
                .foregroundStyle(.onSurfaceVariant)
            Button(action: onPick) {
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
