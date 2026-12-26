import SwiftUI

/// 지운 사진은 앱이 읽을 수 없어(docs/adr/0026) 사진 앱에서 되돌리는 방법만 보인다.
/// 순서는 iOS 26.5 의 사진 앱에서 따라 해 보았다.
struct TrashScreen: View {
    private let steps: [LocalizedStringResource] = [
        .recoverOpenCollections, .recoverOpenDeleted, .recoverUnlock, .recoverOne, .recoverMany,
    ]

    var body: some View {
        GroupList(title: .trash) {
            Section { GroupRow(.trashMessage, .trashDetail) }
            Section {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    HStack(alignment: .firstTextBaseline, spacing: 12) {
                        Text(index + 1, format: .number)
                            .textRole(.titleMedium)
                            .foregroundStyle(.onSurfaceVariant)
                        Text(step)
                            .textRole(.bodyLarge)
                            .foregroundStyle(.onSurface)
                    }
                    .padding(.vertical, 4)
                    .accessibilityElement(children: .combine)
                }
            } header: {
                GroupTitle(.recoverTitle)
            }
            Section {
                GroupRow(.trashExpiry, .trashExpiryDetail)
                GroupRow(.trashEverywhere, .trashEverywhereDetail)
            } header: {
                GroupTitle(.trashNotes)
            }
        }
    }
}
