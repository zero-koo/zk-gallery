import SwiftUI

/// 달마다 날짜를 놓고 사진이 있는 날에 그날의 표지를 깐다. 화면의 제목은 맨 위에 보이는 달이다.
struct CalendarScreen: View {
    /// 아직 읽지 못했으면 nil 이다.
    let calendar: PhotoCalendar?
    let library: any PhotoLibrary
    let keptPlace: KeptPlace<HeldWeek>
    let onOpen: (Day) -> Void
    @State private var seenMonth: Date?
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
        calendar?.months.first { $0.start == seenMonth } ?? calendar?.months.first
    }

    @ViewBuilder private var content: some View {
        if let calendar {
            GeometryReader { window in
                // 처음에는 높이 없이 재어 온다. 그 크기로 놓으면 작은 칸 수백 개를 만들고 버린다.
                if window.size.height > 0 {
                    MonthList(
                        layout: CalendarLayout(calendar: calendar, width: window.size.width, header: header.value),
                        library: library, seenMonth: $seenMonth, keptPlace: keptPlace, onOpen: onOpen
                    )
                }
            }
            // safeAreaBar 로 두면 다른 자리에 다녀온 뒤 막대의 흐림이 큰 제목까지 덮는다.
            .safeAreaInset(edge: .top, spacing: 0) {
                WeekdayNames(calendar: calendar.calendar).background(.surface, ignoresSafeAreaEdges: .horizontal)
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

/// 보이는 달만 셈한 자리에 놓는다. 까닭은 격자(`LaidGrid`)와 같다.
private struct MonthList: View {
    let layout: CalendarLayout
    let library: any PhotoLibrary
    @Binding var seenMonth: Date?
    let keptPlace: KeptPlace<HeldWeek>
    let onOpen: (Day) -> Void

    @State private var scroll = GridScroll()
    @State private var position = ScrollPosition()
    /// 넘긴 높이를 [step] 으로 끊은 것. 이것이 바뀔 때만 달을 다시 놓는다.
    @State private var steps = 0
    @State private var viewport: CGFloat = 0
    /// 맨 위에 보이는 주와, 그것이 제 높이에 있는 동안의 넘긴 높이. 맨 위를 보고 있으면 nil 이다.
    /// 다시 놓은 뒤로 넘기지 않았으면 그대로 둔다. 다시 잡으면 화면을 돌릴 때마다 조금씩 밀린다.
    @State private var kept: (held: HeldWeek, offset: CGFloat)?

    private static let step: CGFloat = 120
    /// 화면 밖에 미리 놓는 높이.
    private static let ahead: CGFloat = 240

    var body: some View {
        ScrollView {
            months.frame(height: layout.height, alignment: .top)
        }
        .scrollPosition($position)
        .scrollIndicators(.hidden)
        .onScrollGeometryChange(for: GridScroll.Place.self) {
            GridScroll.Place($0)
        } action: { old, place in
            scroll.place = place
            viewport = place.viewport
            let isResized = old.top != place.top || old.viewport != place.viewport
            if place.viewport > 0, let restored = keptPlace.takeRestored() {
                keep(restored, in: layout)
            } else if isResized, !scroll.isMoving, let kept {
                keep(kept.held, in: layout)
            } else {
                hold(at: place.offset)
                follow(place.offset, in: layout)
            }
        }
        .onScrollPhaseChange { _, phase in scroll.isMoving = phase != .idle }
        .onChange(of: layout) { _, new in
            if let kept { keep(kept.held, in: new) } else { follow(scroll.place.offset, in: new) }
        }
        .overlay(alignment: .topTrailing) {
            FastScroller(height: layout.height, scroll: scroll) { offset in
                layout.calendar.months[layout.month(at: offset)].start
            } onScroll: {
                position.scrollTo(y: $0)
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

    private func follow(_ offset: CGFloat, in layout: CalendarLayout) {
        let steps = Int((max(offset, 0) / Self.step).rounded(.down))
        if steps != self.steps { self.steps = steps }
        let month = layout.calendar.months[layout.month(at: offset)].start
        if month != seenMonth { seenMonth = month }
    }

    // MARK: 보던 자리

    private func hold(at offset: CGFloat) {
        guard offset > 0 else {
            kept = nil
            keptPlace.keep(nil)
            return
        }
        if let kept, abs(kept.offset - offset) < 1 { return }
        kept = (layout.hold(at: offset), offset)
        keptPlace.keep(kept?.held)
    }

    private func keep(_ held: HeldWeek, in layout: CalendarLayout) {
        let offset = min(max(layout.offset(for: held), 0), max(layout.height - viewport, 0))
        kept = offset > 0 ? (held, offset) : nil
        keptPlace.keep(kept?.held)
        if offset != scroll.place.offset { position.scrollTo(y: offset) }
        follow(offset, in: layout)
    }
}
