import SwiftUI

/// 앨범의 목록에서 보고 있는 자리.
struct HeldAlbums: Codable, Equatable {
    var side = AlbumsSide.albums
    var shown = AlbumsShown.all
    /// 맨 위에 보이는 앨범.
    var top: Album.ID?
    var tags = HeldTags()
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

/// 앨범 화면에서 보고 있는 쪽.
enum AlbumsSide: String, Codable, CaseIterable {
    case albums, tags

    fileprivate var name: LocalizedStringResource { self == .albums ? .albums : .tags }
}

/// 앨범이나 태그의 목록. 제목에서 바꿔 본다.
struct AlbumsScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let photos: PhotosByDay?
    let library: any PhotoLibrary
    /// 사용자가 고른 사진만 보인다.
    let isPartial: Bool
    let keptPlace: KeptPlace<HeldAlbums>
    let onOpenAlbum: (Album.ID) -> Void
    let onOpenTag: (Tag.ID) -> Void
    @State private var place = HeldAlbums()
    @State private var width: CGFloat?

    var body: some View {
        Group {
            switch place.side {
            case .albums: AlbumList(library: library, isPartial: isPartial, place: $place, onOpen: onOpenAlbum)
            case .tags: TagList(photos: photos, library: library, place: $place.tags, onOpen: onOpenTag)
            }
        }
        .background(.surface)
        // 자리가 .largeTitle 이면 VoiceOver 가 단추를 찾지 못하고, 목록을 넘기면 사라진다.
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                // 막대의 높이는 글자를 따라 커지지 않는다.
                SideTitles(chosen: $place.side, room: width.map { $0 - Self.besideTitles }).dynamicTypeSize(...DynamicTypeSize.xxLarge)
            }
            .sharedBackgroundVisibility(.hidden)
        }
        .toolbar(removing: .title)
        .navigationBarTitleDisplayMode(.inline)
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
        .onAppear { if let restored = keptPlace.takeRestored() { place = restored } }
        .onChange(of: place) { keptPlace.keep(place) }
        .scrollEdgeEffectStyle(.hard, for: .top)
    }

    /// 막대에서 제목이 쓰지 못하는 너비. 양쪽 끝과 더하기 단추, 그 사이다.
    private static let besideTitles: CGFloat = 100
}

/// 나란히 적은 큰 제목. 누른 쪽을 본다. [room] 에 모두 들어갈 때까지 함께 줄인다. 넘치면 시스템이 막대에서 빼고 「…」 단추에 넣는다.
private struct SideTitles: View {
    @Binding var chosen: AlbumsSide
    /// 아직 재지 않았으면 nil 이다.
    let room: CGFloat?
    @ScaledMetric(relativeTo: .largeTitle) private var largest = 34

    private static let gap: CGFloat = 16

    var body: some View {
        let bothNames = AlbumsSide.allCases.map { String(localized: $0.name) }.joined()
        let size = room.map { MenuName.font(for: [bothNames], in: $0 - Self.gap, largest: largest)?.pointSize ?? 9 } ?? largest
        HStack(spacing: Self.gap) {
            ForEach(AlbumsSide.allCases, id: \.self) { side in
                let isChosen = side == chosen
                Button {
                    chosen = side
                } label: {
                    Text(side.name)
                        .font(.system(size: size, weight: isChosen ? .bold : .medium))
                        .foregroundStyle(isChosen ? .onSurface : .onSurfaceVariant)
                        .fixedSize()
                        .frame(minHeight: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityShowsLargeContentViewer { Text(side.name) }
                .accessibilityAddTraits(isChosen ? [.isHeader, .isSelected] : [])
            }
        }
    }
}

/// 앨범마다 최근 사진을 이은 띠로 놓는다.
private struct AlbumList: View {
    let library: any PhotoLibrary
    let isPartial: Bool
    @Binding var place: HeldAlbums
    let onOpen: (Album.ID) -> Void
    @Environment(AlbumStore.self) private var store
    @State private var isNaming = false

    var body: some View {
        content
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
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        isNaming = true
                    } label: {
                        Label(String(localized: .newAlbum), systemImage: "plus")
                    }
                }
            }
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
