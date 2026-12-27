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
    @State private var position = ScrollPosition(edge: .top)
    @State private var hasFailed = false
    @FocusState private var isTyping: Bool
    @Environment(\.verticalSizeClass) private var height

    /// 고른 사진 가운데 [count] 장에 이 태그를 바로 달았다. 아래의 태그를 단 것은 세지 않는다.
    private struct Choice: Identifiable {
        let id: Tag.ID
        let path: TagPath
        let count: Int
    }

    /// 가로로 든 아이폰에서 적을 때는 글 칸과 태그만 남긴다. 다 두면 키보드 위에 태그가 한 줄도 남지 않는다.
    private var isLow: Bool { height == .compact && isTyping }

    var body: some View {
        VStack(spacing: 0) {
            Group {
                if !isLow {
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
                }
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
        .onChange(of: store.book != nil, initial: true) {
            if first == nil, store.book != nil { first = choices.filter { $0.count > 0 }.map(\.id) }
        }
        .alert(Text(.tagNotChanged), isPresented: $hasFailed) {}
    }

    private var field: some View {
        let read = TagPath.read(typed)
        return VStack(alignment: .leading, spacing: 4) {
            TextField(text: $typed) { Text(.tagName) }
                .submitLabel(.done)
                .focused($isTyping)
                .onSubmit {
                    // 이어서 적을 수 있게 키보드를 둔다. 빈칸에서 완료를 누르면 내려간다.
                    if read != .empty { isTyping = true }
                    if case .usable(let path) = read { add(path) }
                }
                .tagNameField()
                .contentShape(.rect)
                .gesture(Tap { _ in isTyping = true })
            TagNote(read: read, showsHint: !isLow).padding(.horizontal, 16)
        }
        .padding(.top, isLow ? 16 : 0)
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

    private var choices: [Choice] {
        store.book?.inOrder.map { Choice(id: $0.id, path: $0.path, count: $0.photos.intersection(photos).count) } ?? []
    }

    private var shown: [Choice] {
        guard let first else { return [] }
        let isFound = TagPath.search(typed)
        let found = choices.filter { isFound?($0.path) ?? true }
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

extension View {
    /// 태그의 이름을 적는 칸.
    func tagNameField() -> some View {
        textRole(.bodyLarge)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled()
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .frame(minHeight: 52)
            .background(.surfaceContainer, in: .rect(cornerRadius: 16))
    }
}

/// 이름을 적는 칸 아래의 말. 쓸 수 없는 까닭과 합쳐지는 것은 화면 낭독기가 스스로 읽는다. 비어 있는 것은 아직 적지 않은 것이라 알리지 않는다.
struct TagNote: View {
    let read: TagPath.Typed
    var merges = false
    var showsHint = true

    private var isProblem: Bool { read == .markInside || read == .tooLong }

    private var warning: LocalizedStringResource? {
        switch read {
        case .markInside: .tagMarkInside
        case .tooLong: .tagTooLong(TagPath.maxLength)
        case .empty, .usable: merges ? .tagMerges : nil
        }
    }

    var body: some View {
        ZStack(alignment: .leading) {
            if let text = warning ?? (showsHint ? .tagNameHint : nil) {
                Text(text)
                    .textRole(.bodyMedium)
                    .foregroundStyle(isProblem ? .error : .onSurfaceVariant)
            }
        }
        .onChange(of: warning?.key) {
            if let warning { AccessibilityNotification.Announcement(String(localized: warning)).post() }
        }
    }
}
