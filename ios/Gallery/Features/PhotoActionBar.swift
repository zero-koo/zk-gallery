import SwiftUI

/// 전체 화면의 사진이나 고른 사진에 할 일.
struct PhotoActionBar: View {
    let isFavorite: Bool
    let sharing: Sharing
    let abilities: PhotoAbilities
    let onShare: () -> Void
    let onSetFavorite: (Bool) -> Void
    let onAddToAlbum: () -> Void
    let onDelete: () -> Void
    @Environment(\.isWideWindow) private var isWide

    static let height: CGFloat = 64

    var body: some View {
        HStack(spacing: 12) {
            RoundGlassButton(name: .share, symbol: "square.and.arrow.up", size: Self.height, action: onShare)
                .disabled(!sharing.isIdle)
                .sharePanel(sharing)
            if !isWide { Spacer(minLength: 0) }
            ViewThatFits(in: .horizontal) {
                pills(isStacked: false)
                pills(isStacked: true)
            }
            if !isWide { Spacer(minLength: 0) }
            RoundGlassButton(name: .deletePhoto, symbol: "trash", size: Self.height, action: onDelete)
                .disabled(!abilities.canDelete)
        }
        .padding(.horizontal, 20)
    }

    private func pills(isStacked: Bool) -> some View {
        HStack(spacing: 8) {
            pill(.favorites, symbol: isFavorite ? "star.fill" : "star", isLit: isFavorite, isStacked: isStacked) {
                onSetFavorite(!isFavorite)
            }
            .disabled(!abilities.canFavorite)
            .opacity(abilities.canFavorite ? 1 : 0.4)
            .accessibilityAddTraits(isFavorite ? [.isToggle, .isSelected] : .isToggle)
            pill(.album, symbol: "rectangle.stack.badge.plus", isLit: false, isStacked: isStacked, action: onAddToAlbum)
                .accessibilityLabel(Text(.addToAlbum))
        }
    }

    /// 이름이 옆에 들어가지 않으면([isStacked]) 아이콘 아래에 둔다.
    private func pill(
        _ name: LocalizedStringResource, symbol: String, isLit: Bool, isStacked: Bool, action: @escaping () -> Void
    ) -> some View {
        let layout = isStacked ? AnyLayout(VStackLayout(spacing: 2)) : AnyLayout(HStackLayout(spacing: 7))
        return Button(action: action) {
            layout {
                Image(systemName: symbol)
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundStyle(isLit ? .tertiaryFixedDim : .onSurface)
                    .shadow(color: .black.opacity(isLit ? 0.3 : 0), radius: 0, y: 1)
                Text(name)
                    .textRole(isStacked ? .labelMedium : .titleMedium)
                    .foregroundStyle(.onSurface)
                    .lineLimit(1)
            }
            .padding(.horizontal, isStacked ? 16 : 20)
            .frame(minHeight: Self.height)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .capsule)
    }
}
