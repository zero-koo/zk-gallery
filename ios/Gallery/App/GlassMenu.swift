import SwiftUI

/// 화면 위에 뜨는 유리 메뉴. 왼쪽 아래의 알약과 오른쪽 아래의 더보기 단추다.
struct GlassMenu: View {
    @Binding var place: Place
    @ScaledMetric(relativeTo: .caption) private var scaledName = 12

    private static let margin: CGFloat = 20
    private static let roundButton: CGFloat = 64
    private static let plateInset: CGFloat = 6
    private static let gap: CGFloat = 8

    /// 이보다 커지면 이름끼리 붙는다. 더 큰 글자는 길게 누르면 뜨는 시스템의 큰 이름표가 보인다.
    private var largestName: CGFloat { min(scaledName, 18) }
    private var height: CGFloat { 48 + largestName * 4 / 3 }

    var body: some View {
        GeometryReader { window in
            let room = window.size.width - Self.margin * 2 - Self.roundButton - Self.gap
            let tabWidth = min(72, (room - Self.plateInset * 2) / CGFloat(MenuTab.allCases.count))
            GlassEffectContainer {
                HStack {
                    tabs(width: tabWidth)
                    Spacer(minLength: Self.gap)
                    moreButton
                }
                .padding(.horizontal, Self.margin)
            }
        }
        .frame(height: height)
        .padding(.bottom, Self.margin)
    }

    private func tabs(width: CGFloat) -> some View {
        let nameSize = MenuName.size(for: MenuTab.allCases.map { String(localized: $0.name) }, in: width - 4, largest: largestName)
        return HStack(spacing: 0) {
            ForEach(MenuTab.allCases, id: \.self) { tab in
                let selected = tab == place.selectedTab
                Button {
                    place.go(to: tab)
                } label: {
                    VStack(spacing: 2) {
                        Image(systemName: tab.symbol)
                            .symbolVariant(selected ? .fill : .none)
                            .font(.system(size: 20, weight: .semibold))
                            .frame(height: 24)
                        if let nameSize {
                            Text(tab.name)
                                .font(.system(size: nameSize, weight: .bold))
                                .lineLimit(1)
                                .fixedSize()
                        }
                    }
                    .foregroundStyle(selected ? .menuSelected : .onSurface)
                    .frame(width: width, height: height - Self.plateInset * 2)
                    .background(selected ? .menuSelectedPlate : .clear, in: .capsule)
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
        let selected = place.more != nil
        return Menu {
            ForEach(MoreItem.allCases, id: \.self) { item in
                Toggle(isOn: Binding(get: { place.more == item }, set: { _ in place.more = item })) {
                    Label(String(localized: item.name), systemImage: item.symbol)
                }
            }
        } label: {
            Image(systemName: "ellipsis")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(selected ? .menuSelected : .onSurface)
                .frame(width: Self.roundButton - Self.plateInset * 2, height: Self.roundButton - Self.plateInset * 2)
                .background(selected ? .menuSelectedPlate : .clear, in: .circle)
                .padding(Self.plateInset)
                .contentShape(.circle)
        }
        .menuOrder(.fixed)
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .circle)
        .accessibilityLabel(Text(.more))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
