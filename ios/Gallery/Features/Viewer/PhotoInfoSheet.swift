import SwiftUI

/// 사진의 정보. 모르는 것은 줄을 두지 않는다.
struct PhotoInfoSheet: View {
    let photo: Photo.ID
    let library: any PhotoLibrary
    @State private var details: PhotoDetails?
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        List {
            if let details {
                row(.infoDate, details.taken.formatted(.dateTime.year().month(.wide).day().weekday(.wide).hour().minute()))
                if let name = details.name { row(.infoName, name) }
                row(.infoSize, size(of: details))
                if !details.albums.isEmpty { row(.infoAlbum, details.albums.joined(separator: ", ")) }
            }
        }
        .scrollContentBackground(.hidden)
        .presentationBackground(.surface)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .task {
            details = await library.details(of: photo)
            if details == nil { dismiss() }
        }
    }

    private func size(of details: PhotoDetails) -> String {
        let pixels = "\(Int(details.size.width)) × \(Int(details.size.height))"
        guard let bytes = details.bytes else { return pixels }
        return "\(pixels) · \(bytes.formatted(.byteCount(style: .file)))"
    }

    private func row(_ name: LocalizedStringResource, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(name)
                .textRole(.labelMedium)
                .foregroundStyle(.onSurfaceVariant)
            Text(value)
                .textRole(.bodyLarge)
                .foregroundStyle(.onSurface)
                .textSelection(.enabled)
        }
        .accessibilityElement(children: .combine)
    }
}
