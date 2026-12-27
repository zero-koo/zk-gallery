import SwiftUI

/// [photos] 에 단 태그를 보이고, 달고 뗀다. 누를 때마다 바로 담고, 여러 개를 이어서 달 수 있게 스스로 닫히지 않는다.
/// 처음부터 달려 있던 태그와 여기서 적어 단 태그가 위에 온다. 누른 줄이 손가락 밑에서 움직이지 않게, 눌러 단 것은 옮기지 않는다.
struct TagChoices: View {
    let photos: Set<Photo.ID>
    @Environment(TagStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var typed = ""
    /// 위에 둘 태그. 읽기 전에는 nil 이다.
    @State private var first: [Tag.ID]?
    @State private var choices: [Choice] = []
    @State private var position = ScrollPosition(edge: .top)
    @State private var hasFailed = false
    @FocusState private var isTyping: Bool

    /// 고른 사진 가운데 [count] 장에 이 태그를 바로 달았다. 아래의 태그를 단 것은 세지 않는다.
    private struct Choice: Identifiable {
        let id: Tag.ID
        let path: TagPath
        let count: Int
    }

    var body: some View {
        VStack(spacing: 0) {
            Group {
                HStack {
                    Text(photos.count == 1 ? .tags : .tagsOfPhotos(photos.count))
                        .textRole(.titleMedium)
                        .foregroundStyle(.onSurface)
                        .accessibilityAddTraits(.isHeader)
                    Spacer()
                    RoundGlassButton(name: .close, symbol: "xmark", size: 44) { dismiss() }
                }
                .padding(.top, 20)
                .padding(.bottom, 12)
                if store.book != nil { field }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 16)
            .tagRowsWidth()
            if store.isUnreadable { TagsUnreadable() } else { list }
        }
        .presentationBackground(.surface)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .onChange(of: store.book, initial: true) { read() }
        .alert(Text(.tagNotChanged), isPresented: $hasFailed) {}
    }

    private var field: some View {
        let read = TagPath.read(typed)
        return VStack(alignment: .leading, spacing: 4) {
            TextField(text: $typed) { Text(.tagName) }
                .textRole(.bodyLarge)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .submitLabel(.done)
                .focused($isTyping)
                .onSubmit {
                    // 이어서 적을 수 있게 키보드를 둔다. 빈칸에서 완료를 누르면 내려간다.
                    if read != .empty { isTyping = true }
                    if case .usable(let path) = read { add(path) }
                }
                .padding(.horizontal, 16)
                .frame(minHeight: 52)
                .background(.surfaceContainer, in: .rect(cornerRadius: 16))
                .contentShape(.rect)
                .onTapGesture { isTyping = true }
            TagProblem(read: read, otherwise: .tagNameHint).padding(.horizontal, 16)
        }
        .padding(.bottom, 8)
    }

    private var list: some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                if case .usable(let path) = TagPath.read(typed), store.book?.has(path) == false {
                    row(symbol: "plus", name: Text(.addNewTag(path.text))) { add(path) }
                }
                ForEach(shown) { row(for: $0) }
            }
            .padding(.vertical, 8)
            .tagRowsWidth()
        }
        .scrollPosition($position)
        .onChange(of: typed) { position.scrollTo(edge: .top) }
    }

    private var shown: [Choice] {
        guard let first else { return [] }
        let isFound = TagPath.search(typed)
        let found = choices.filter { isFound($0.path) }
        let above = first.compactMap { id in found.first { $0.id == id } }
        return above + found.filter { !first.contains($0.id) }
    }

    /// 고른 사진의 일부에만 달린 태그를 누르면 모두에 단다.
    private func row(for choice: Choice) -> some View {
        let isOn = choice.count == photos.count
        let isSome = !isOn && choice.count > 0
        return row(
            symbol: isOn ? "checkmark.circle.fill" : isSome ? "minus.circle.fill" : "circle", isLit: isOn || isSome,
            name: Text(verbatim: choice.path.text), detail: isSome ? Text(.taggedPhotos(choice.count)) : nil
        ) {
            if !typed.isEmpty {
                typed = ""
                putFirst(choice.id)
            }
            if !store.set(choice.id, on: photos, isOn: !isOn) { hasFailed = true }
        }
        .accessibilityAddTraits(isOn ? [.isToggle, .isSelected] : .isToggle)
    }

    private func row(symbol: String, isLit: Bool = false, name: Text, detail: Text? = nil, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: symbol)
                    .font(.system(size: 24))
                    .foregroundStyle(isLit ? .accent : .onSurfaceVariant)
                    .frame(width: 28)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    name.textRole(.bodyLarge).foregroundStyle(.onSurface).lineLimit(3)
                    detail?.textRole(.bodyMedium).foregroundStyle(.onSurfaceVariant)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            .frame(minHeight: 52)
            .contentShape(.rect)
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(.plain)
    }

    private func read() {
        guard let book = store.book else { return }
        choices = book.inOrder.map { entry in
            Choice(id: entry.id, path: entry.path, count: entry.photos.intersection(photos).count)
        }
        if first == nil { first = choices.filter { $0.count > 0 }.map(\.id) }
    }

    private func add(_ path: TagPath) {
        guard let id = store.add(path, to: photos) else {
            hasFailed = true
            return
        }
        typed = ""
        putFirst(id)
    }

    private func putFirst(_ id: Tag.ID) {
        first = [id] + (first ?? []).filter { $0 != id }
        position.scrollTo(edge: .top)
    }
}

/// 적은 이름을 쓸 수 없는 까닭. 비어 있는 것은 아직 적지 않은 것이라 알리지 않는다.
struct TagProblem: View {
    let read: TagPath.Typed
    var otherwise: LocalizedStringResource?

    private var problem: LocalizedStringResource? {
        switch read {
        case .markInside: .tagMarkInside
        case .tooLong: .tagTooLong(TagPath.maxLength)
        case .empty, .usable: nil
        }
    }

    var body: some View {
        if let text = problem ?? otherwise {
            Text(text)
                .textRole(.bodyMedium)
                .foregroundStyle(problem == nil ? .onSurfaceVariant : .error)
                .onChange(of: problem?.key) { if let problem { AccessibilityNotification.Announcement(String(localized: problem)).post() } }
        }
    }
}
