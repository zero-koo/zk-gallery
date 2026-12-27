import SwiftUI

/// 위쪽 막대에서 펼치는 할 일.
struct MoreMenu<Items: View>: View {
    var name: LocalizedStringResource = .more
    @ViewBuilder let items: Items

    var body: some View {
        Menu {
            items
        } label: {
            Label(String(localized: name), systemImage: "ellipsis")
        }
    }
}
