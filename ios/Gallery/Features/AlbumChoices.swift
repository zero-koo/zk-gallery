import SwiftUI

/// 새 앨범과, 사진을 넣을 수 있는 내 앨범.
struct AlbumChoices: View {
    let photos: [Photo.ID]
    let library: any PhotoLibrary
    let onDone: (LocalizedStringResource) -> Void
    @Environment(AlbumStore.self) private var store
    @State private var isNaming = false
    /// 한 번만 넣는다. 판이 닫히는 사이에 또 누르면 다른 앨범에도 들어간다.
    @State private var isAdding = false

    private static let cover: CGFloat = 56

    var body: some View {
        List {
            Section {
                row(Text(.newAlbum), count: nil, action: { isNaming = true }, cover: { icon("plus") })
                ForEach((store.albums ?? []).filter(\.abilities.canAdd)) { album in
                    row(album.shownName, count: album.count, action: { add(to: album.id, name: album.name) }) {
                        if let photo = album.strip.first {
                            PhotoThumbnail(photo: photo, side: Self.cover, library: library)
                        } else {
                            icon("photo")
                        }
                    }
                }
            } header: {
                GroupTitle(.addToAlbum)
            }
            .listRowBackground(Color.clear)
            .listRowSeparator(.hidden)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .contentMargins(.top, 16, for: .scrollContent)
        .presentationBackground(.surface)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .disabled(isAdding)
        // 먼저 닫으면 넣은 것을 알리지 못한다.
        .interactiveDismissDisabled(isAdding)
        .albumNameAlert(isPresented: $isNaming, title: .newAlbum, confirm: .createAndAdd) { name in
            isAdding = true
            Task {
                if let id = await store.create(named: name) { add(to: id, name: name) } else { onDone(.notAddedToAlbum) }
            }
        }
    }

    private func add(to album: Album.ID, name: String?) {
        isAdding = true
        Task {
            let name = name ?? String(localized: .albumWithoutName)
            switch await store.add(photos, to: album) {
            case nil: onDone(.notAddedToAlbum)
            case 0: onDone(.alreadyInAlbum(name))
            case let count?: onDone(.addedToAlbum(photos: count, name))
            }
        }
    }

    private func icon(_ symbol: String) -> some View {
        Color(.surfaceContainer).overlay { Image(systemName: symbol).foregroundStyle(.onSurfaceVariant) }
    }

    private func row(_ name: Text, count: Int?, action: @escaping () -> Void, @ViewBuilder cover: () -> some View) -> some View {
        Button(action: action) {
            HStack(spacing: 16) {
                cover()
                    .frame(width: Self.cover, height: Self.cover)
                    .clipShape(.rect(cornerRadius: 16))
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    name.textRole(.bodyLarge).foregroundStyle(.onSurface).lineLimit(2)
                    if let count { Text(.photoCount(count)).textRole(.bodyMedium).foregroundStyle(.onSurfaceVariant) }
                }
                Spacer(minLength: 0)
            }
            .contentShape(.rect)
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(.plain)
    }
}
