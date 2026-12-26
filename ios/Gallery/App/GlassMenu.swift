import SwiftUI

/// 화면 위에 뜨는 유리 메뉴. 왼쪽 아래의 알약과 오른쪽 아래의 더보기 단추다.
struct GlassMenu: View {
    @Binding var state: MenuState
    /// 아직 읽지 못했으면 nil 이다.
    let favorites: Int?
    /// 오른쪽에 선 판이 차지하는 너비. 있으면 더보기 단추가 메뉴 옆으로 온다.
    var sidePanel: CGFloat = 0
    @ScaledMetric(relativeTo: .caption) private var scaledName = 12

    /// 목록의 마지막 줄과 메뉴 사이.
    static let gapAbove: CGFloat = 12
    static let margin: CGFloat = 20
    private static let roundButton: CGFloat = 64
    private static let plateInset: CGFloat = 6
    private static let gap: CGFloat = 8

    /// 이보다 커지면 이름끼리 붙는다. 더 큰 글자는 길게 누르면 뜨는 시스템의 큰 이름표가 보인다.
    private var largestName: CGFloat { min(scaledName, 18) }
    private var height: CGFloat { 48 + largestName * 4 / 3 }

    var body: some View {
        GeometryReader { window in
            let side = window.size.width < 320 ? 8 : Self.margin
            let room = window.size.width - sidePanel - side * 2 - Self.roundButton - Self.gap
            let tabWidth = min(72, (room - Self.plateInset * 2) / CGFloat(MenuTab.allCases.count))
            GlassEffectContainer {
                HStack {
                    tabs(width: tabWidth)
                    if sidePanel > 0 { Spacer().frame(width: 16) } else { Spacer(minLength: Self.gap) }
                    moreButton
                }
                .padding(.horizontal, side)
            }
        }
        .frame(height: height)
        .padding(.bottom, Self.margin)
    }

    private func tabs(width: CGFloat) -> some View {
        let nameFont = MenuName.font(for: MenuTab.allCases.map { String(localized: $0.name) }, in: width - 4, largest: largestName)
        return HStack(spacing: 0) {
            ForEach(MenuTab.allCases, id: \.self) { tab in
                let selected = tab == state.selectedTab
                Button {
                    state.go(to: tab)
                } label: {
                    VStack(spacing: 2) {
                        Image(systemName: tab.symbol)
                            .symbolVariant(selected ? .fill : .none)
                            .font(.system(size: 20, weight: .semibold))
                            .frame(height: 24)
                        if let nameFont {
                            Text(tab.name)
                                .font(Font(nameFont))
                                .lineLimit(1)
                                .fixedSize()
                        }
                    }
                    .foregroundStyle(selected ? .menuSelected : .onSurface)
                    .frame(width: width, height: height - Self.plateInset * 2)
                    .background { if selected { plate(.capsule) } }
                    .contentShape(.capsule)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(tab.name))
                .accessibilityAddTraits(selected ? .isSelected : [])
                .accessibilityShowsLargeContentViewer {
                    Label(String(localized: tab.name), systemImage: tab.symbol)
                }
            }
        }
        .padding(Self.plateInset)
        .glassEffect(.regular.interactive(), in: .capsule)
    }

    private var moreButton: some View {
        let selected = state.more != nil
        return Menu {
            ForEach(MoreItem.allCases, id: \.self) { item in
                Toggle(isOn: Binding(get: { state.more == item }, set: { _ in state.more = item })) {
                    Text(item.name)
                    if item == .favorites, let favorites { Text(.photoCount(favorites)) }
                    Image(systemName: item.symbol)
                }
            }
        } label: {
            Image(systemName: "ellipsis")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(selected ? .menuSelected : .onSurface)
                .frame(width: Self.roundButton - Self.plateInset * 2, height: Self.roundButton - Self.plateInset * 2)
                .background { if selected { plate(.circle) } }
                .padding(Self.plateInset)
                .contentShape(.circle)
        }
        .menuOrder(.fixed)
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .circle)
        .accessibilityLabel(Text(.more))
        .accessibilityAddTraits(selected ? .isSelected : [])
        .accessibilityShowsLargeContentViewer {
            Label(String(localized: .more), systemImage: "ellipsis")
        }
    }

    /// 그림자가 없으면 흰 바탕 위에서 고른 판이 보이지 않는다.
    private func plate(_ shape: some Shape) -> some View {
        shape.fill(.menuSelectedPlate.shadow(.drop(color: .black.opacity(0.16), radius: 4, y: 2)))
    }
}
