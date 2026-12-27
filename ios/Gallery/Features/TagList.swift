import SwiftUI

/// 태그의 목록에서 보고 있는 자리.
struct HeldTags: Codable, Equatable {
    /// 펼친 태그.
    var open: Set<Tag.ID> = []
    var search = ""
    /// 맨 위에 보이는 태그.
    var top: Tag.ID?
}

/// 태그 목록의 한 줄. [depth] 는 위에 있는 태그의 수다.
nonisolated struct TagRow: Equatable, Identifiable {
    let tag: Tag
    let depth: Int
    let hasLower: Bool
    var id: Tag.ID { tag.id }
}

extension [Tag] {
    /// 펼친 태그([open]) 아래의 것까지. 받은 태그는 위의 것 바로 뒤에 그 아래의 것이 온다.
    nonisolated func rows(open: Set<Tag.ID>) -> [TagRow] {
        var closed: TagPath?
        return enumerated().compactMap { place, tag in
            if let closed, tag.path.isUnder(closed) { return nil }
            closed = open.contains(tag.id) ? nil : tag.path
            let next = place + 1 < count ? self[place + 1].path : nil
            return TagRow(tag: tag, depth: tag.path.names.count - 1, hasLower: next?.isUnder(tag.path) == true)
        }
    }
}

/// 층으로 놓인 태그. 찾는 동안에는 찾은 태그를 층 없이 전체 이름으로 보인다.
struct TagList: View {
    /// 아직 읽지 못했으면 nil 이다.
    let photos: PhotosByDay?
    let library: any PhotoLibrary
    @Binding var place: HeldTags
    let onOpen: (Tag.ID) -> Void
    @Environment(TagStore.self) private var store

    var body: some View {
        content
            .navigationTitle(Text(.tags))
            .task(id: Counted(book: store.book, photos: photos)) { if let photos { await store.count(in: photos) } }
    }

    @ViewBuilder private var content: some View {
        if store.isUnreadable {
            TagsUnreadable()
        } else if let tags = store.tags {
            if tags.isEmpty {
                Guide(message: .noTags, detail: .noTagsDetail)
            } else {
                found(in: tags)
                    .searchable(text: $place.search, placement: .navigationBarDrawer(displayMode: .always), prompt: Text(.searchTags))
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }
        } else {
            Color(.surface)
        }
    }

    @ViewBuilder private func found(in tags: [Tag]) -> some View {
        let isSearching = !place.search.isEmpty
        let rows =
            isSearching
            ? tags.filter { TagPath.search(place.search)($0.path) }.map { TagRow(tag: $0, depth: 0, hasLower: false) }
            : tags.rows(open: place.open)
        if rows.isEmpty {
            Guide(message: .noTagFound)
        } else {
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(rows) { row in
                        TagItem(
                            row: row, name: isSearching ? row.tag.path.text : row.tag.path.names.last ?? "",
                            isOpen: place.open.contains(row.id), library: library, onOpen: { onOpen(row.id) },
                            onToggle: { withAnimation { place.open.formSymmetricDifference([row.id]) } })
                    }
                }
                .scrollTargetLayout()
                .tagRowsWidth()
            }
            .scrollPosition(id: $place.top, anchor: .top)
            // 목록은 보던 줄을 붙잡으므로, 그대로 두면 글을 고칠 때 새로 맞는 태그가 화면 위로 숨는다.
            .onChange(of: place.search) { place.top = rows.first?.id }
        }
    }

    private struct Counted: Equatable {
        let book: TagBook?
        let photos: PhotosByDay?
    }
}

extension View {
    /// 넓은 화면에서 이름과 끝의 단추가 멀어지지 않게 멈춘다.
    func tagRowsWidth() -> some View { frame(maxWidth: 640).frame(maxWidth: .infinity) }
}

struct TagsUnreadable: View {
    @Environment(TagStore.self) private var store

    var body: some View {
        Guide(
            message: .tagsUnreadable, detail: .tagsUnreadableDetail,
            action: .init(name: .tryAgain) { Task { await store.read() } })
    }
}

private struct TagItem: View {
    let row: TagRow
    let name: String
    let isOpen: Bool
    let library: any PhotoLibrary
    let onOpen: () -> Void
    let onToggle: () -> Void

    private static let cover: CGFloat = 56
    /// 깊은 태그도 이름의 자리가 남게 이 층부터는 더 들이지 않는다.
    private static let deepest = 4

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onOpen) {
                HStack(spacing: 16) {
                    cover
                        .frame(width: Self.cover, height: Self.cover)
                        .clipShape(.rect(cornerRadius: 16))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: name).textRole(.bodyLarge).foregroundStyle(.onSurface).lineLimit(2)
                        Text(.photoCount(row.tag.count)).textRole(.bodyMedium).foregroundStyle(.onSurfaceVariant)
                    }
                    .multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                }
                .padding(.vertical, 8)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            // 층은 눈에만 보인다. 낭독기는 전체 이름을 읽는다.
            .accessibilityLabel(Text(verbatim: row.tag.path.text))
            .accessibilityValue(Text(.photoCount(row.tag.count)))
            if row.hasLower {
                Button(action: onToggle) {
                    Image(systemName: "chevron.down")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.onSurfaceVariant)
                        .rotationEffect(.degrees(isOpen ? 180 : 0))
                        .frame(width: 48, height: 48)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(.lowerTags(row.tag.path.text)))
                .accessibilityValue(Text(isOpen ? .expanded : .collapsed))
            }
        }
        .padding(.leading, 16 + 24 * CGFloat(min(row.depth, Self.deepest)))
        .padding(.trailing, row.hasLower ? 4 : 16)
    }

    @ViewBuilder private var cover: some View {
        if let photo = row.tag.cover {
            PhotoThumbnail(photo: photo, side: Self.cover, library: library)
        } else {
            Color(.surfaceContainer).overlay { Image(systemName: "tag").foregroundStyle(.onSurfaceVariant) }
        }
    }
}
