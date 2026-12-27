import SwiftUI

/// 태그와 그 아래의 태그를 단 사진의 격자. 태그의 이름을 바꾸고 지운다.
struct TagScreen: View {
    let id: Tag.ID
    let library: any PhotoLibrary
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void
    @Environment(TagStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var seenMonth: Date?
    @State private var isNaming = false
    @State private var isDeleting = false
    @State private var hasFailed = false

    private var photos: PhotosByDay? { store.photos(with: id) }
    private var path: TagPath? { store.book?[id]?.path }

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? Text(verbatim: path?.text ?? ""))
            .navigationSubtitle(seenMonth.flatMap { photos?.name(ofMonth: $0) } ?? Text(verbatim: ""))
            .selectionBar(selection, canStart: photos?.photos.isEmpty == false)
            .toolbar { if !selection.isOn, path != nil { menu } }
            .navigationBarTitleDisplayMode(.inline)
            .scrollEdgeEffectStyle(.hard, for: .top)
            .sheet(isPresented: $isNaming) { if let path { TagNameSheet(id: id, path: path) } }
            .alert(Text(.deleteTagQuestion(path?.text ?? "")), isPresented: $isDeleting) {
                Button(role: .destructive) {
                    if !store.delete(id) { hasFailed = true }
                } label: {
                    Text(.deleteTag)
                }
                Button(role: .cancel) {
                } label: {
                    Text(.cancel)
                }
            } message: {
                let lower = path.flatMap { store.book?.lower(than: $0).count } ?? 0
                if lower > 0 {
                    Text("\(Text(.deleteTagWithLower(lower))) \(Text(.deleteTagKeepsPhotos))")
                } else {
                    Text(.deleteTagKeepsPhotos)
                }
            }
            .alert(Text(.tagNotChanged), isPresented: $hasFailed) {}
            // 방금 지웠거나, 되살린 화면의 태그가 없다.
            .onChange(of: store.book != nil && path == nil, initial: true) { if $1 { dismiss() } }
    }

    @ViewBuilder private var content: some View {
        if store.isUnreadable {
            TagsUnreadable()
        } else if let photos {
            if photos.photos.isEmpty {
                Guide(message: .tagEmpty)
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

    private var menu: some ToolbarContent {
        ToolbarItem(placement: .topBarTrailing) {
            MoreMenu(name: .manageTag) {
                Button(action: { isNaming = true }, label: { Text(.rename) })
                Button(role: .destructive, action: { isDeleting = true }, label: { Text(.deleteTag) })
            }
        }
    }
}

/// 전체 이름을 고친다. 빗금으로 다른 태그의 아래로 옮길 수도 있다. 있는 태그와 겹치면 알리고 단추를 「합치기」로 바꾼다.
/// 시스템의 알림 창에는 글 칸 아래에 그 말을 둘 자리가 없어 판으로 만든다.
private struct TagNameSheet: View {
    let id: Tag.ID
    let path: TagPath
    @Environment(TagStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var typed: String
    @State private var hasFailed = false
    @FocusState private var isTyping: Bool

    init(id: Tag.ID, path: TagPath) {
        self.id = id
        self.path = path
        _typed = State(initialValue: path.text)
    }

    var body: some View {
        let read = TagPath.read(typed)
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 8) {
                    TextField(text: $typed, axis: .vertical) { Text(.tagName) }
                        .textRole(.bodyLarge)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .focused($isTyping)
                        // 여러 줄이면 자리 글이 이름으로 읽히지 않는다.
                        .accessibilityLabel(Text(.tagName))
                        .padding(16)
                        .background(.surfaceContainer, in: .rect(cornerRadius: 16))
                    TagProblem(read: read, otherwise: merges(read) ? .tagMerges : .tagNameHint)
                        .padding(.horizontal, 16)
                }
                .padding(16)
                .tagRowsWidth()
            }
            .navigationTitle(Text(.rename))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button(action: { dismiss() }, label: { Text(.cancel) }) }
                ToolbarItem(placement: .confirmationAction) {
                    Button {
                        guard case .usable(let new) = read else { return }
                        if store.rename(id, to: new) { dismiss() } else { hasFailed = true }
                    } label: {
                        Text(merges(read) ? .merge : .save)
                    }
                    .disabled({ if case .usable = read { false } else { true } }())
                }
            }
        }
        .presentationBackground(.surface)
        .presentationDetents([.medium, .large])
        .onAppear { isTyping = true }
        .alert(Text(.tagNotChanged), isPresented: $hasFailed) {}
    }

    /// 자기 아래로 옮길 때는 아래의 태그도 함께 내려가 합쳐지지 않는다.
    private func merges(_ read: TagPath.Typed) -> Bool {
        guard case .usable(let new) = read, let book = store.book else { return false }
        return book.has(new) && new.key != path.key && !new.isUnder(path)
    }
}
