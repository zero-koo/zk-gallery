import SwiftUI

/// 앨범의 목록에서 보고 있는 자리.
struct HeldAlbums: Codable, Equatable {
    var shown = AlbumsShown.all
    /// 맨 위에 보이는 앨범.
    var top: Album.ID?
}

/// 앨범의 목록에 보일 것.
enum AlbumsShown: String, Codable, CaseIterable {
    case all, mine, device

    fileprivate var name: LocalizedStringResource {
        switch self {
        case .all: .albumsAll
        case .mine: .albumsMine
        case .device: .albumsDevice
        }
    }

    fileprivate var nothing: LocalizedStringResource { self == .device ? .noPhotos : .noAlbums }

    fileprivate func has(_ album: Album) -> Bool {
        switch self {
        case .all: true
        case .mine: album.kind == .mine
        case .device: album.kind == .device
        }
    }
}

/// 앨범의 목록. 앨범마다 최근 사진을 이은 띠로 놓는다.
struct AlbumsScreen: View {
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    let keptPlace: KeptPlace<HeldAlbums>
    let onOpen: (Album.ID) -> Void
    @Environment(AlbumStore.self) private var store
    @State private var place = HeldAlbums()
    @State private var isNaming = false

    var body: some View {
        content
            .background(.surface)
            // safeAreaBar 로 두면 다른 자리에 다녀온 뒤 막대의 흐림이 큰 제목까지 덮는다.
            .safeAreaInset(edge: .top, spacing: 0) {
                VStack(alignment: .leading, spacing: 4) {
                    ChoiceChips(choices: AlbumsShown.allCases, chosen: $place.shown) { Text($0.name) }
                    if isPartial {
                        Text(.albumsNeedFullAccess)
                            .textRole(.bodyMedium)
                            .foregroundStyle(.onSurfaceVariant)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.bottom, 4)
                .background(.surface, ignoresSafeAreaEdges: .horizontal)
            }
            .navigationTitle(Text(.albums))
            .onAppear { if let restored = keptPlace.takeRestored() { place = restored } }
            .onChange(of: place) { keptPlace.keep(place) }
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        isNaming = true
                    } label: {
                        Label(String(localized: .newAlbum), systemImage: "plus")
                    }
                }
            }
            .scrollEdgeEffectStyle(.hard, for: .top)
            .albumNameAlert(isPresented: $isNaming, title: .newAlbum, confirm: .create) { name in
                Task { if let id = await store.create(named: name) { onOpen(id) } else { store.hasFailed = true } }
            }
    }

    @ViewBuilder private var content: some View {
        if let albums = store.albums?.filter(place.shown.has) {
            if albums.isEmpty {
                Guide(message: place.shown.nothing)
            } else {
                GeometryReader { window in
                    let columns = window.size.width >= Columns.wideWindow ? 2 : 1
                    let width = (window.size.width - 14 * 2 - 12 * CGFloat(columns - 1)) / CGFloat(columns)
                    ScrollView {
                        LazyVGrid(columns: Array(repeating: GridItem(.fixed(width), spacing: 12), count: columns), spacing: 12) {
                            ForEach(albums) { album in
                                Button {
                                    onOpen(album.id)
                                } label: {
                                    AlbumStrip(album: album, width: width, library: library)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                        .scrollTargetLayout()
                        .padding(.vertical, 8)
                    }
                    .scrollPosition(id: $place.top, anchor: .top)
                }
            }
        } else {
            Color(.surface)
        }
    }
}

/// 사진을 이은 띠와 그 위의 이름표. 사진이 모자라면 남은 자리는 비워 둔다.
private struct AlbumStrip: View {
    let album: Album
    let width: CGFloat
    let library: any PhotoLibrary

    /// 사진 하나의 너비를 높이로 나눈 것.
    private static let photoRatio: CGFloat = 0.86
    private static let gap: CGFloat = 2

    var body: some View {
        let photoWidth = (width - Self.gap * CGFloat(Album.stripCount - 1)) / CGFloat(Album.stripCount)
        let height = width / CGFloat(Album.stripCount) / Self.photoRatio
        HStack(spacing: Self.gap) {
            ForEach(album.strip) { PhotoThumbnail(photo: $0, side: height, library: library).frame(width: photoWidth) }
        }
        .frame(width: width, height: height, alignment: .leading)
        .background(.surfaceContainer)
        .overlay {
            if album.strip.isEmpty { Image(systemName: "photo").font(.system(size: 24)).foregroundStyle(.onSurfaceVariant) }
        }
        .overlay(alignment: .bottomLeading) { namePlate }
        .clipShape(.rect(cornerRadius: 30))
        .contentShape(.rect(cornerRadius: 30))
        .accessibilityElement()
        .accessibilityLabel(album.shownName)
        .accessibilityValue(Text(.photoCount(album.count)))
    }

    private var namePlate: some View {
        HStack(spacing: 8) {
            album.shownName.textRole(.titleMedium)
            Text(album.count, format: .number).textRole(.bodyMedium).fontWeight(.medium).layoutPriority(1)
        }
        .lineLimit(1)
        .foregroundStyle(.onSurface)
        .padding(.horizontal, 17)
        .padding(.vertical, 6)
        .frame(minHeight: 42)
        .glassEffect(.regular, in: .capsule)
        .padding(10)
        .dynamicTypeSize(...DynamicTypeSize.accessibility2)
    }
}

extension Album {
    var shownName: Text { name.map { Text(verbatim: $0) } ?? Text(.albumWithoutName) }
}
