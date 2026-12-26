import SwiftUI

/// 앨범에 넣을 사진. 판을 열 때마다 다른 것이다.
struct PhotosToAdd: Identifiable {
    let id = UUID()
    let photos: [Photo.ID]
}

extension View {
    /// [photos] 가 있으면 넣을 앨범을 고르는 판을 연다. 판이 닫힌 뒤에 [onDone] 으로 알릴 글을 준다.
    func addToAlbumSheet(
        _ photos: Binding<PhotosToAdd?>, library: any PhotoLibrary, theme: ColorScheme? = nil,
        onDone: @escaping (LocalizedStringResource) -> Void
    ) -> some View {
        modifier(AddToAlbum(photos: photos, library: library, theme: theme, onDone: onDone))
    }
}

private struct AddToAlbum: ViewModifier {
    @Binding var photos: PhotosToAdd?
    let library: any PhotoLibrary
    let theme: ColorScheme?
    let onDone: (LocalizedStringResource) -> Void
    @State private var result: LocalizedStringResource?

    func body(content: Content) -> some View {
        content.sheet(item: $photos) {
            if let result { onDone(result) }
            result = nil
        } content: { adding in
            AlbumChoices(photos: adding.photos, library: library) {
                result = $0
                photos = nil
            }
            .preferredColorScheme(theme)
        }
    }
}

/// 새 앨범과, 사진을 넣을 수 있는 내 앨범.
private struct AlbumChoices: View {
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
