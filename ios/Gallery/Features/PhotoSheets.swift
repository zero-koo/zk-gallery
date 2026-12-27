import SwiftUI

/// 사진을 넘겨받아 아래에서 올라오는 판.
struct PhotoSheet: Codable, Equatable, Identifiable {
    enum Kind: String, Codable {
        case addToAlbum, tags
    }

    let kind: Kind
    let photos: [Photo.ID]
    var id: Kind { kind }
}

extension View {
    /// [sheet] 가 있으면 그 판을 연다. 판이 닫힌 뒤에 [onDone] 으로 알릴 글을 준다.
    func photoSheet(
        _ sheet: Binding<PhotoSheet?>, library: any PhotoLibrary, theme: ColorScheme? = nil,
        onDone: @escaping (LocalizedStringResource) -> Void
    ) -> some View {
        modifier(PhotoSheets(sheet: sheet, library: library, theme: theme, onDone: onDone))
    }
}

private struct PhotoSheets: ViewModifier {
    @Binding var sheet: PhotoSheet?
    let library: any PhotoLibrary
    let theme: ColorScheme?
    let onDone: (LocalizedStringResource) -> Void
    @State private var result: LocalizedStringResource?

    func body(content: Content) -> some View {
        content.sheet(item: $sheet) {
            if let result { onDone(result) }
            result = nil
        } content: { opened in
            Group {
                switch opened.kind {
                case .addToAlbum:
                    AlbumChoices(photos: opened.photos, library: library) {
                        result = $0
                        sheet = nil
                    }
                case .tags: TagChoices(photos: Set(opened.photos))
                }
            }
            .preferredColorScheme(theme)
        }
    }
}
