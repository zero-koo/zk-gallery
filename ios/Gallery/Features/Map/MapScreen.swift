import SwiftUI

/// 사진을 찍은 곳에 놓은 지도. 찍은 곳을 켰고 보일 사진이 있을 때만 애플 지도를 만든다.
struct MapScreen: View {
    let model: MapModel
    let library: any PhotoLibrary
    /// 화면 아래에서 메뉴가 가리는 높이.
    let menuRoom: CGFloat
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let links: Links
    @Environment(Settings.self) private var settings

    /// 지도에서 다른 화면을 여는 길.
    struct Links {
        let onOpen: (Photo.ID, FoundCluster) -> Void
        let onShowAll: (PlaceKey) -> Void
    }

    var body: some View {
        content
            .toolbarVisibility(.hidden, for: .navigationBar)
            // 묶음의 격자에서 뒤로 단추가 읽는 이름이다.
            .navigationTitle(Text(.map))
    }

    @ViewBuilder private var content: some View {
        if !settings.values.readsPlaces {
            Guide(message: .placeMessage, detail: .placePromise, action: .init(name: .placeStart) { settings.values.readsPlaces = true })
        } else if let clusters = model.clusters {
            if let area = clusters.area {
                PlacesOnMap(
                    model: model, clusters: clusters, area: area, library: library, menuRoom: menuRoom, opened: opened,
                    cellSpace: cellSpace,
                    links: links)
            } else {
                Guide(message: .noPlaces, detail: .noPlacesDetail)
            }
        } else {
            Color(.surface).ignoresSafeArea()
        }
    }
}

private struct PlacesOnMap: View {
    let model: MapModel
    let clusters: PlaceClusters
    let area: MapArea
    let library: any PhotoLibrary
    let menuRoom: CGFloat
    let opened: Photo.ID?
    let cellSpace: Namespace.ID
    let links: MapScreen.Links
    @State private var isDrawn = true
    @State private var panelHeight: CGFloat = 0

    private static let labelHeight: CGFloat = 48

    var body: some View {
        GeometryReader { window in
            let safe = window.safeAreaInsets
            let isWide = MapPanel.isBeside(windowWidth: window.size.width + safe.leading + safe.trailing)
            let side = isWide && model.selected != nil ? MapPanel.sideWidth : 0
            ZStack(alignment: .topLeading) {
                MapCanvas(
                    model: model, clusters: clusters, start: area, selected: model.selected,
                    covered: UIEdgeInsets(
                        top: safe.top + 8 + Self.labelHeight, left: safe.leading,
                        bottom: model.selected == nil || isWide ? menuRoom : panelHeight + MapPanel.bottomMargin,
                        right: safe.trailing + side),
                    library: library,
                    events: .init(
                        onLevel: model.move(to:), onPick: model.select, onPickNothing: model.unselect,
                        onDrawn: { drawn in withAnimation { isDrawn = drawn } })
                )
                .ignoresSafeArea()
                .accessibilityLabel(Text(.map))
                shade(safe.top)
                VStack(alignment: .leading, spacing: 8) {
                    if model.selected != nil, !isWide {
                        RoundGlassButton(name: .back, symbol: "chevron.backward", size: Self.labelHeight, action: model.unselect)
                    } else {
                        MapLabel(count: clusters.photos.count)
                    }
                    if !isDrawn { notDrawn }
                }
                // 줄어들 너비가 있어야 창의 단추를 비켜도 이름표의 글이 잘리지 않는다.
                .frame(maxWidth: .infinity, alignment: .leading)
                .containerCornerOffset(.leading, sizeToFit: true)
                .padding(.top, 8)
                .padding(.leading, 16)
                .padding(.trailing, 16 + side)
                .dynamicTypeSize(...DynamicTypeSize.accessibility2)
                panel(isWide: isWide, height: window.size.height)
            }
        }
        .animation(.smooth(duration: 0.3), value: model.selected == nil)
        .background(.surface)
    }

    @ViewBuilder private func panel(isWide: Bool, height: CGFloat) -> some View {
        if let selected = model.selected {
            MapPanel(
                selected: selected, today: .now, library: library, opened: opened, cellSpace: cellSpace, links: links,
                keptPlace: model.keptPanel, isBeside: isWide,
                largestHeight: height * 0.7
            )
            .onGeometryChange(for: CGFloat.self) {
                $0.size.height
            } action: {
                panelHeight = $0
            }
            .padding(.horizontal, isWide ? 0 : 12)
            .padding(.bottom, isWide ? 0 : MapPanel.bottomMargin)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: isWide ? .trailing : .bottom)
            .ignoresSafeArea(.container, edges: .bottom)
            .transition(.move(edge: isWide ? .trailing : .bottom).combined(with: .opacity))
            .accessibilityAction(.escape, model.unselect)
        }
    }

    /// 시스템 막대의 시각이 지도의 글자와 섞이지 않게 그 자리에 바탕을 깔고, 그 아래로 옅어지게 한다.
    private func shade(_ bar: CGFloat) -> some View {
        LinearGradient(
            stops: [
                .init(color: .surface.opacity(0.9), location: 0), .init(color: .surface.opacity(0.8), location: bar / (bar + 16)),
                .init(color: .surface.opacity(0), location: 1),
            ],
            startPoint: .top, endPoint: .bottom
        )
        .frame(height: bar + 16)
        .frame(maxWidth: .infinity)
        .opacity(bar == 0 ? 0 : 1)
        .ignoresSafeArea()
        .allowsHitTesting(false)
    }

    private var notDrawn: some View {
        Text(.mapNotLoaded)
            .textRole(.bodyMedium)
            .foregroundStyle(.onSurface)
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .frame(maxWidth: 360, alignment: .leading)
            .fixedSize(horizontal: false, vertical: true)
            .glassEffect(.regular, in: .rect(cornerRadius: 24))
            .onAppear { AccessibilityNotification.Announcement(String(localized: .mapNotLoaded)).post() }
    }
}

private struct MapLabel: View {
    let count: Int
    @Environment(\.dynamicTypeSize) private var textSize

    var body: some View {
        let layout =
            textSize.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading, spacing: 2)) : AnyLayout(HStackLayout(spacing: 10))
        return layout { facts }
            .padding(.horizontal, 20)
            .padding(.vertical, 10)
            .frame(minHeight: 48)
            .glassEffect(.regular, in: .rect(cornerRadius: 24))
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.isHeader)
    }

    @ViewBuilder private var facts: some View {
        Text(.map)
            .textRole(.titleMedium)
            .foregroundStyle(.onSurface)
        Text(.mapPhotos(count))
            .textRole(.bodyMedium)
            .foregroundStyle(.onSurface)
    }
}
