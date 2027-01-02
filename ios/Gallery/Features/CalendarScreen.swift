import SwiftUI

/// 달마다 날짜를 놓고 사진이 있는 날에 그날의 표지를 깐다. 화면의 제목은 맨 위에 보이는 달이다.
struct CalendarScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let calendar: PhotoCalendar?
    let library: any PhotoLibrary
    let keptPlace: KeptPlace<HeldWeek>
    let onOpen: (Day) -> Void
    @State private var seenMonth: Date?
    @State private var weekdaysHeight: CGFloat = 0
    @Environment(\.statusHeight) private var statusHeight
    /// 큰 제목이 접힌 막대의 높이. 글자의 크기와 기기가 달라도 같다(iOS 26.5).
    private static let foldedBar: CGFloat = 54
    private let header = MonthHeaderHeight()

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(seen.map { Text($0.start, format: .dateTime.month(.wide)) } ?? Text(.calendar))
            .navigationSubtitle(seen.map { $0.summary(withYear: true) } ?? "")
            // 기본값은 어두운 사진이 밑에 오면 라이트에서도 막대를 회색으로 바꾼다.
            .scrollEdgeEffectStyle(.hard, for: .top)
    }

    private var seen: PhotoCalendar.Month? {
        calendar?.months.first { $0.start == seenMonth } ?? calendar?.months.last
    }

    @ViewBuilder private var content: some View {
        if let calendar {
            GeometryReader { window in
                // 처음에는 높이 없이 재어 온다. 그 크기로 놓으면 작은 칸 수백 개를 만들고 버린다.
                if window.size.height > 0 {
                    let foldedTop = statusHeight + Self.foldedBar + weekdaysHeight
                    MonthList(
                        layout: CalendarLayout(calendar: calendar, width: window.size.width, header: header.value),
                        viewport: window.size.height, fold: max(window.safeAreaInsets.top - foldedTop, 0), library: library,
                        seenMonth: $seenMonth, keptPlace: keptPlace, onOpen: onOpen
                    )
                }
            }
            // safeAreaBar 로 두면 다른 자리에 다녀온 뒤 막대의 흐림이 큰 제목까지 덮는다.
            .safeAreaInset(edge: .top, spacing: 0) {
                WeekdayNames(calendar: calendar.calendar).background(.surface, ignoresSafeAreaEdges: .horizontal)
                    .onGeometryChange(for: CGFloat.self) {
                        $0.size.height
                    } action: {
                        weekdaysHeight = $0
                    }
            }
        } else {
            Color(.surface)
        }
    }
}

/// 날짜마다 요일까지 읽으므로 화면 낭독기에는 없다.
private struct WeekdayNames: View {
    let calendar: Calendar

    var body: some View {
        HStack(spacing: 0) {
            ForEach(0..<7, id: \.self) { column in
                Text(verbatim: calendar.shortWeekdaySymbols[(calendar.firstWeekday - 1 + column) % 7])
                    .textRole(.labelMedium)
                    .foregroundStyle(.onSurfaceVariant)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity)
            }
        }
        // 더 커지면 이름끼리 붙는다.
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .padding(.horizontal, CalendarLayout.side)
        .padding(.vertical, 6)
        .accessibilityHidden(true)
    }
}

/// 요일 줄 위로 넘어간 날을 바탕으로 덮는다. 막대의 흐림은 요일 줄에 닿지 않을 때가 있어 그 사이로 날이 비친다.
/// 큰 제목은 스크롤 뷰 안에서 첫 주의 위에 있다. 요일의 바탕을 위로 늘리거나 스크롤 뷰를 자르면 함께 사라지므로 날이 있는 곳만 덮는다.
private struct PassedCover: View {
    var body: some View {
        Color(.surface)
            .visualEffect { cover, place in cover.offset(y: -place.frame(in: .scrollView).maxY) }
            .clipped()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

/// 보이는 달만 셈한 자리에 놓는다. 까닭은 격자(`LaidGrid`)와 같다.
private struct MonthList: View {
    let layout: CalendarLayout
    /// 큰 제목이 접힐 때까지 남은 높이. 스크롤 뷰의 여백으로 셈하면 접힌 뒤에도 잠깐 옛 값이 온다.
    let fold: CGFloat
    let library: any PhotoLibrary
    @Binding var seenMonth: Date?
    let keptPlace: KeptPlace<HeldWeek>
    let onOpen: (Day) -> Void

    @State private var scroll = GridScroll()
    @State private var position = ScrollPosition()
    /// 넘긴 높이를 [step] 으로 끊은 것. 이것이 바뀔 때만 달을 다시 놓는다.
    @State private var steps: Int
    @State private var viewport: CGFloat
    /// 큰 제목이 접힌 때의 보이는 높이. 제목을 접고 펴도 그대로여서 창의 크기가 바뀐 것만 가려낸다.
    @State private var foldedViewport: CGFloat = 0
    /// 큰 제목을 접을 만큼 넘길 수 있게 하는 가장 작은 높이.
    @State private var leastHeight: CGFloat = 0
    /// 맨 위에 보이는 주와, 그것이 제 높이에 있는 동안의 넘긴 높이와 보이는 높이. 달력의 끝을 보고 있으면 nil 이다.
    /// 사용자나 앱이 넘길 때만 다시 잡는다. 까닭은 격자(`LaidGrid`)와 같다.
    @State private var kept: (held: HeldWeek, offset: CGFloat, viewport: CGFloat)?

    private static let step: CGFloat = 120
    /// 화면 밖에 미리 놓는 높이.
    private static let ahead: CGFloat = 240

    /// 처음 그릴 때부터 달력의 끝에 있는 달을 놓는다. [viewport] 는 처음 놓일 때의 높이다.
    init(
        layout: CalendarLayout, viewport: CGFloat, fold: CGFloat, library: any PhotoLibrary, seenMonth: Binding<Date?>,
        keptPlace: KeptPlace<HeldWeek>, onOpen: @escaping (Day) -> Void
    ) {
        self.layout = layout
        self.fold = fold
        self.library = library
        _seenMonth = seenMonth
        self.keptPlace = keptPlace
        self.onOpen = onOpen
        _steps = State(initialValue: Self.steps(to: layout.end(in: viewport)))
        _viewport = State(initialValue: viewport)
    }

    var body: some View {
        ScrollView {
            months.frame(height: max(layout.height, leastHeight), alignment: .top)
                .background { ScrollMark(scroll: scroll) }
                .overlay { PassedCover() }
        }
        .scrollPosition($position)
        .defaultScrollAnchor(.bottom, for: .initialOffset)
        .scrollIndicators(.hidden)
        .onScrollGeometryChange(for: GridScroll.Place.self) {
            GridScroll.Place($0)
        } action: { old, place in
            scroll.place = place
            viewport = place.viewport
            if abs(foldedViewport - place.viewport - fold) >= 1 {
                foldedViewport = place.viewport + fold
                scroll.letGo()
            }
            let isResized = old.top != place.top || old.viewport != place.viewport
            if place.viewport > 0, let restored = keptPlace.takeRestored() {
                keep(restored, in: layout)
            } else if isResized, !scroll.isScrolling {
                keep(kept?.held, in: layout)
            } else if scroll.isScrolling {
                hold(at: place.offset)
                follow(place.offset, in: layout)
            } else {
                scroll.onSettled { follow(scroll.place.offset, in: layout) }
            }
        }
        .onScrollPhaseChange { _, phase, context in
            // 멈춘 자리는 멈췄다고 알린 뒤에 올 때가 있다.
            if phase == .idle, scroll.isMoving {
                let offset = GridScroll.Place(context.geometry).offset
                hold(at: offset)
                follow(offset, in: layout)
            }
            scroll.isMoving = phase != .idle
        }
        .onChange(of: layout) { old, new in
            if old.cell != new.cell { scroll.letGo() }
            keep(kept?.held, in: new)
        }
        .onChange(of: fold) { if !scroll.isScrolling { keep(kept?.held, in: layout) } }
        .overlay(alignment: .topTrailing) {
            FastScroller(height: layout.height, scroll: scroll) { offset in
                layout.calendar.months[layout.month(at: offset)].start
            } onScroll: {
                // 맨 위에 닿으면 큰 제목이 펴지며 다시 놓는다. 그때 끌기 전의 자리로 돌아가지 않게 먼저 잡는다.
                hold(at: $0)
                position.scrollTo(y: $0)
                follow($0, in: layout)
            }
        }
    }

    private var months: some View {
        let top = CGFloat(steps) * Self.step
        let seen = layout.month(at: top - Self.ahead)...layout.month(at: top + Self.step + viewport + Self.ahead)
        return ZStack(alignment: .topLeading) {
            Color.clear
            ForEach(Array(zip(seen, layout.calendar.months[seen])), id: \.1.start) { index, _ in
                MonthView(layout: layout, index: index, library: library, onOpen: onOpen)
                    .equatable()
                    .offset(y: layout.top(ofMonth: index))
            }
        }
    }

    private static func steps(to offset: CGFloat) -> Int { Int((max(offset, 0) / step).rounded(.down)) }

    private func follow(_ offset: CGFloat, in layout: CalendarLayout) {
        scroll.cancelSettling()
        let steps = Self.steps(to: offset)
        if steps != self.steps { self.steps = steps }
        let month = layout.calendar.months[layout.month(at: offset)].start
        if month != seenMonth { seenMonth = month }
    }

    // MARK: 보던 자리

    private func hold(at offset: CGFloat) {
        // 제목이 접히면 넘기지 않아도 달력의 끝이 보일 수 있다.
        if let kept, kept.viewport == viewport, abs(kept.offset - offset) < 1 { return }
        guard offset < layout.end(in: viewport) - 1 else {
            kept = nil
            keptPlace.keep(nil)
            return
        }
        kept = (layout.hold(at: offset), offset, viewport)
        keptPlace.keep(kept?.held)
    }

    /// 달력의 끝을 보고 있었으면(nil) 새로 생긴 달이 보이게 끝에 둔다.
    private func keep(_ held: HeldWeek?, in layout: CalendarLayout) {
        let end = layout.end(in: viewport)
        // 큰 제목이 접힐 만큼 넘기지 않으면 시스템은 제목을 편 채 달력만 올린다. 접힐 때까지 넘기면 높이가 바뀌어 제자리에 다시 놓인다.
        leastHeight = end > 0 ? viewport + fold : 0
        let place = held.map { min(max(layout.offset(for: $0), 0), end) } ?? end
        let offset = place > 0 ? max(place, fold) : 0
        kept = held.map { ($0, offset, viewport) }
        keptPlace.keep(kept?.held)
        if abs(offset - scroll.place.offset) >= 1 { position.scrollTo(y: offset) }
        follow(offset, in: layout)
    }
}
