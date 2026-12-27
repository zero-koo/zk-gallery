import SwiftUI

/// 설정처럼 줄을 둥근 묶음에 모은 화면.
struct GroupList<Rows: View>: View {
    let title: LocalizedStringResource
    @ViewBuilder let rows: Rows
    @State private var width: CGFloat = 0

    var body: some View {
        List {
            rows
                .listRowBackground(Color(.surfaceContainerLow))
                .listRowSeparator(.hidden)
        }
        .gesture(SwitchTouch())
        .scrollContentBackground(.hidden)
        .contentMargins(.horizontal, max(16, (width - widestText) / 2), for: .scrollContent)
        .background(.surface)
        .onGeometryChange(for: CGFloat.self) {
            $0.size.width
        } action: {
            width = $0
        }
        .navigationTitle(Text(title))
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// 넓은 화면에서 글이 한 줄로 길어지지 않게 멈춘다.
private let widestText: CGFloat = 640

extension View {
    /// 줄글을 `GroupList` 와 같은 너비로 가운데에 둔다.
    func proseWidth() -> some View {
        frame(maxWidth: widestText, alignment: .leading)
            .padding(16)
            .frame(maxWidth: .infinity)
    }
}

/// 묶음 위에 적는 제목.
struct GroupTitle: View {
    let text: LocalizedStringResource

    init(_ text: LocalizedStringResource) { self.text = text }

    var body: some View {
        Text(text)
            .textRole(.titleMedium)
            .foregroundStyle(.onSurface)
            .textCase(nil)
            .accessibilityAddTraits(.isHeader)
    }
}

/// 이름과 설명이 있는 한 줄.
struct GroupRow: View {
    let name: Text
    let detail: Text

    init(_ name: LocalizedStringResource, _ detail: LocalizedStringResource) {
        self.init(name: Text(name), detail: Text(detail))
    }

    init(name: Text, detail: Text) {
        self.name = name
        self.detail = detail
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            name
                .textRole(.bodyLarge)
                .foregroundStyle(.onSurface)
            detail
                .textRole(.bodyMedium)
                .foregroundStyle(.onSurfaceVariant)
        }
        .padding(.vertical, 4)
        .accessibilityElement(children: .combine)
    }
}
