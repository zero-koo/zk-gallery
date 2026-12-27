import SwiftUI

/// 전체 화면의 사진이나 고른 사진에 할 일.
struct PhotoActionBar: View {
    let isFavorite: Bool
    let sharing: Sharing
    let abilities: PhotoAbilities
    let onShare: () -> Void
    let onSetFavorite: (Bool) -> Void
    let onSheet: (PhotoSheet.Kind) -> Void
    let onDelete: () -> Void
    @Environment(\.isWideWindow) private var isWide
    @ScaledMetric(relativeTo: .caption) private var scaledName = 12

    static let height: CGFloat = 64
    private static let gap: CGFloat = 12
    private static let pillInset: CGFloat = 6

    private struct Item {
        let name: LocalizedStringResource
        let symbol: String
        var spoken: LocalizedStringResource?
        /// 켜고 끄는 것이 아니면 nil 이다.
        var isOn: Bool?
        let isEnabled: Bool
        let action: () -> Void
    }

    private var items: [Item] {
        [
            Item(
                name: .favorites, symbol: isFavorite ? "star.fill" : "star", isOn: isFavorite, isEnabled: abilities.canFavorite,
                action: { onSetFavorite(!isFavorite) }),
            Item(
                name: .album, symbol: "rectangle.stack.badge.plus", spoken: .addToAlbum, isEnabled: true, action: { onSheet(.addToAlbum) }),
            Item(name: .tags, symbol: "tag", isEnabled: abilities.canTag, action: { onSheet(.tags) }),
        ]
    }

    /// 이보다 커지면 이름끼리 붙는다.
    private var largestName: CGFloat { min(scaledName, 18) }

    var body: some View {
        GeometryReader { window in
            // 좁은 창에서는 둥근 단추를 줄여 알약 안의 단추도 누를 만큼 넓게 둔다.
            let isTight = window.size.width < 336
            let button = isTight ? 48 : Self.height
            let side: CGFloat = isTight ? 8 : 20
            let room = window.size.width - side * 2 - button * 2 - Self.gap * 2
            HStack(spacing: Self.gap) {
                RoundGlassButton(name: .share, symbol: "square.and.arrow.up", size: button, action: onShare)
                    .disabled(!sharing.isIdle)
                    .sharePanel(sharing)
                ViewThatFits(in: .horizontal) {
                    pill { besideIcon($0) }
                    pill { [each = (room - Self.pillInset * 2) / CGFloat(items.count)] in belowIcon($0, width: each) }
                }
                .frame(maxWidth: isWide ? nil : .infinity)
                RoundGlassButton(name: .deletePhoto, symbol: "trash", size: button, action: onDelete)
                    .disabled(!abilities.canDelete)
            }
            .padding(.horizontal, side)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .frame(height: max(Self.height, 48 + largestName * 4 / 3))
    }

    private func pill(@ViewBuilder label: @escaping (Item) -> some View) -> some View {
        HStack(spacing: 0) {
            ForEach(items, id: \.name.key) { item in
                Button(action: item.action) {
                    label(item)
                        .foregroundStyle(.onSurface)
                        .lineLimit(1)
                        .frame(minHeight: Self.height - Self.pillInset * 2)
                        .contentShape(.capsule)
                }
                .buttonStyle(.plain)
                .disabled(!item.isEnabled)
                .opacity(item.isEnabled ? 1 : 0.4)
                .accessibilityLabel(Text(item.spoken ?? item.name))
                .accessibilityAddTraits(item.isOn == nil ? [] : item.isOn == true ? [.isToggle, .isSelected] : .isToggle)
                .accessibilityShowsLargeContentViewer { Label(String(localized: item.name), systemImage: item.symbol) }
            }
        }
        .padding(Self.pillInset)
        .glassEffect(.regular.interactive(), in: .capsule)
    }

    private func besideIcon(_ item: Item) -> some View {
        HStack(spacing: 7) {
            icon(item)
            Text(item.name).textRole(.titleMedium)
        }
        .padding(.horizontal, 14)
    }

    /// 이름이 옆에 들어가지 않으면 메뉴처럼 아이콘 아래에 둔다.
    private func belowIcon(_ item: Item, width: CGFloat) -> some View {
        // 둥근 끝이 이름의 모서리를 깎지 않을 만큼 비운다.
        let font = MenuName.font(for: items.map { String(localized: $0.name) }, in: width * 0.75, largest: largestName)
        return VStack(spacing: 2) {
            icon(item)
            if let font { Text(item.name).font(Font(font)).fixedSize() }
        }
        .frame(width: max(0, width))
    }

    private func icon(_ item: Item) -> some View {
        Image(systemName: item.symbol)
            .font(.system(size: 20, weight: .semibold))
            .frame(height: 24)
            .foregroundStyle(item.isOn == true ? .tertiaryFixedDim : .onSurface)
            .shadow(color: .black.opacity(item.isOn == true ? 0.3 : 0), radius: 0, y: 1)
    }
}
