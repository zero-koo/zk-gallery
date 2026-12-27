import MapKit
import SwiftUI

/// 고른 묶음을 보이는 판. 좁은 창에서는 메뉴가 있던 자리에 뜨고, 넓은 창에서는 지도 옆에 선다.
struct MapPanel: View {
    let selected: FoundCluster
    let today: Date
    let library: any PhotoLibrary
    /// 전체 화면으로 보고 있는 사진. 돌아올 칸이 보이게 그 자리로 넘긴다.
    let opened: Photo.ID?
    let cellSpace: Namespace.ID
    let links: MapScreen.Links
    let keptPlace: KeptPlace<Photo.ID>
    let isBeside: Bool
    let largestHeight: CGFloat
    @State private var contentHeight: CGFloat = 0
    @State private var position = ScrollPosition(idType: Photo.ID.self)
    @Environment(\.dynamicTypeSize) private var textSize

    static let sideWidth: CGFloat = 340
    static let bottomMargin: CGFloat = 20
    private static let edge: CGFloat = 14
    private static let gap: CGFloat = 2

    /// 이보다 넓은 창에서는 판을 오른쪽에 두어도 메뉴와 더보기 단추가 그 옆에 들어간다.
    static func isBeside(windowWidth: CGFloat) -> Bool { windowWidth >= 760 }

    var body: some View {
        Group {
            if isBeside { side } else { bottom }
        }
        .onAppear {
            if let seen = keptPlace.takeRestored() { position.scrollTo(id: seen, anchor: isBeside ? .top : .leading) }
        }
        .onChange(of: position.viewID(type: Photo.ID.self)) { keptPlace.keep($1) }
        .onChange(of: opened) { if let opened { position.scrollTo(id: opened, anchor: .center) } }
        .onChange(of: selected.key.photo) { position.scrollTo(edge: isBeside ? .top : .leading) }
        .accessibilityElement(children: .contain)
        .accessibilityLabel(Text(.photosTakenHere))
    }

    private var bottom: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                ViewThatFits(in: .horizontal) {
                    HStack(alignment: .firstTextBaseline) {
                        title(.titleLarge)
                        Spacer(minLength: 8)
                        facts
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        title(.titleLarge)
                        facts
                    }
                }
                .padding(.init(top: 6, leading: 8, bottom: 14, trailing: 8))
                ScrollView(.horizontal) {
                    LazyHStack(spacing: Self.gap) { photos(side: 116) }
                        .scrollTargetLayout()
                }
                .scrollPosition($position, anchor: .leading)
                .scrollIndicators(.hidden)
                // 메뉴의 자리를 비우는 여백이 앱의 뿌리에서 여기까지 온다.
                .contentMargins(.bottom, 0, for: .scrollContent)
                .frame(height: 116)
                .clipShape(.rect(cornerRadius: 24))
                buttons.padding(.top, 18)
            }
            .padding(Self.edge)
            .onGeometryChange(for: CGFloat.self) {
                $0.size.height
            } action: {
                contentHeight = $0
            }
        }
        .contentMargins(.bottom, 0, for: .scrollContent)
        .scrollBounceBehavior(.basedOnSize)
        .frame(height: min(contentHeight, largestHeight))
        .clipShape(.rect(cornerRadius: 36))
        .glassEffect(.regular, in: .rect(cornerRadius: 36))
    }

    private var side: some View {
        let cell = (Self.sideWidth - Self.edge * 2 - Self.gap * 2) / 3
        return VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                title(.headlineSmall)
                facts
            }
            .padding(.init(top: 16, leading: 6, bottom: 14, trailing: 6))
            ScrollView {
                LazyVGrid(columns: Array(repeating: GridItem(.fixed(cell), spacing: Self.gap), count: 3), spacing: Self.gap) {
                    photos(side: cell)
                }
                .scrollTargetLayout()
            }
            .scrollPosition($position, anchor: .top)
            .contentMargins(.bottom, 0, for: .scrollContent)
            .clipShape(.rect(topLeadingRadius: 24, topTrailingRadius: 24))
            buttons
                .padding(.top, 12)
                .padding(.bottom, Self.bottomMargin)
        }
        .padding(.horizontal, Self.edge)
        .frame(width: Self.sideWidth)
        .background {
            UnevenRoundedRectangle(topLeadingRadius: 32, bottomLeadingRadius: 32)
                .fill(.surface.shadow(.drop(color: .black.opacity(0.16), radius: 12)))
                .ignoresSafeArea()
        }
    }

    private func title(_ role: TextRole) -> some View {
        Text(.photosTakenHere)
            .textRole(role)
            .foregroundStyle(.onSurface)
            .accessibilityAddTraits(.isHeader)
    }

    private var facts: some View {
        Text(.clusterFacts(selected.photos.count, days))
            .textRole(.bodyMedium)
            .foregroundStyle(.onSurfaceVariant)
    }

    /// 하루면 그날, 한 달이면 그달, 더 길면 처음 달과 마지막 달. 올해의 하루에는 해를 적지 않는다.
    private var days: String {
        guard let last = selected.photos.first?.taken, let first = selected.photos.last?.taken else { return "" }
        let calendar = Calendar.current
        let month = Date.FormatStyle.title.year().month(.wide)
        if calendar.isDate(first, inSameDayAs: last) {
            let isThisYear = calendar.isDate(first, equalTo: today, toGranularity: .year)
            return first.formatted(isThisYear ? .title.month(.wide).day() : month.day())
        }
        if calendar.isDate(first, equalTo: last, toGranularity: .month) { return first.formatted(month) }
        return String(localized: .fromTo(first.formatted(month), last.formatted(.dateTime.year().month(.wide))))
    }

    private func photos(side: CGFloat) -> some View {
        ForEach(selected.photos) { photo in
            PhotoCell(photo: photo, side: side, corners: .inside, library: library, isChosen: nil)
                .equatable()
                .matchedTransitionSource(id: photo.id, in: cellSpace)
                .gesture(Tap { _ in links.onOpen(photo.id, selected) })
                .accessibilityAction { links.onOpen(photo.id, selected) }
                .accessibilityAddTraits(.isButton)
        }
    }

    private var buttons: some View {
        // 글자가 크면 반으로 나눈 단추에 이름이 들어가지 않는다.
        let layout =
            isBeside || textSize.isAccessibilitySize ? AnyLayout(VStackLayout(spacing: 8)) : AnyLayout(HStackLayout(spacing: 8))
        return layout {
            button(.showAllPhotos, symbol: "square.grid.2x2", color: .onPrimary, plate: .accentColor) { links.onShowAll(selected.key) }
            button(.appleMaps, symbol: "location", color: .onSurface, plate: .onSurface.opacity(0.1), action: openMaps)
                .accessibilityLabel(Text(.openInAppleMaps))
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private func button(
        _ name: LocalizedStringResource, symbol: String, color: Color, plate: Color, action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 8) {
                Image(systemName: symbol).font(.system(size: 18, weight: .semibold))
                Text(name).textRole(.labelLarge)
            }
            .foregroundStyle(color)
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, minHeight: 48, maxHeight: .infinity)
            .background(plate, in: .capsule)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
    }

    /// 이 묶음 한 곳의 위도와 경도만 넘긴다.
    private func openMaps() {
        let place = selected.cluster.spot.coordinate
        MKMapItem(location: CLLocation(latitude: place.latitude, longitude: place.longitude), address: nil).openInMaps()
    }
}

extension DayCorners {
    /// 판이 모서리를 깎으므로 칸은 모두 각지다.
    fileprivate static let inside = DayCorners(index: 4, count: 9, columns: 3)
}
