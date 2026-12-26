import SwiftUI

/// 전체 화면의 사진이나 고른 사진에 할 일. 「앨범」 알약은 앨범 화면과 함께 더한다(docs/specs/ios-v1.md 의 고르기).
struct PhotoActionBar: View {
    let isFavorite: Bool
    let canShare: Bool
    let abilities: PhotoAbilities
    let onShare: () -> Void
    let onSetFavorite: (Bool) -> Void
    let onDelete: () -> Void
    @Environment(\.horizontalSizeClass) private var width

    static let height: CGFloat = 64

    var body: some View {
        HStack(spacing: 16) {
            RoundGlassButton(name: .share, symbol: "square.and.arrow.up", size: Self.height, action: onShare)
                .disabled(!canShare)
            if width == .compact { Spacer(minLength: 0) }
            favorite
            if width == .compact { Spacer(minLength: 0) }
            RoundGlassButton(name: .deletePhoto, symbol: "trash", size: Self.height, action: onDelete)
                .disabled(!abilities.canDelete)
        }
        .padding(.horizontal, 20)
    }

    private var favorite: some View {
        Button {
            onSetFavorite(!isFavorite)
        } label: {
            let star = Image(systemName: isFavorite ? "star.fill" : "star")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(isFavorite ? .tertiaryFixedDim : .onSurface)
                .shadow(color: .black.opacity(isFavorite ? 0.3 : 0), radius: 0, y: 1)
            let name = Text(.favorites).foregroundStyle(.onSurface).lineLimit(1)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 7) {
                    star
                    name.textRole(.titleMedium)
                }
                VStack(spacing: 2) {
                    star
                    name.textRole(.labelMedium)
                }
            }
            .padding(.horizontal, 24)
            .frame(minHeight: Self.height)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .capsule)
        .disabled(!abilities.canFavorite)
        .opacity(abilities.canFavorite ? 1 : 0.4)
        .accessibilityAddTraits(isFavorite ? [.isToggle, .isSelected] : .isToggle)
    }
}

/// 아이콘 하나인 둥근 유리 단추.
struct RoundGlassButton: View {
    let name: LocalizedStringResource
    let symbol: String
    let size: CGFloat
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(.onSurface)
                .opacity(isEnabled ? 1 : 0.4)
                .frame(width: size, height: size)
                .contentShape(.circle)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(isEnabled), in: .circle)
        .accessibilityLabel(Text(name))
        .accessibilityShowsLargeContentViewer { Label(String(localized: name), systemImage: symbol) }
    }
}
