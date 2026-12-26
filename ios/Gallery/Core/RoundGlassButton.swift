import SwiftUI

/// 아이콘 하나인 둥근 유리 단추.
struct RoundGlassButton: View {
    let name: LocalizedStringResource
    let symbol: String
    let size: CGFloat
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            RoundGlassLabel(symbol: symbol, size: size)
                .opacity(isEnabled ? 1 : 0.4)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(isEnabled), in: .circle)
        .accessibilityLabel(Text(name))
        .accessibilityShowsLargeContentViewer { Label(String(localized: name), systemImage: symbol) }
    }
}

struct RoundGlassLabel: View {
    let symbol: String
    let size: CGFloat

    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: 20, weight: .semibold))
            .foregroundStyle(.onSurface)
            .frame(width: size, height: size)
            .contentShape(.circle)
    }
}
