import CoreGraphics
import Foundation

/// 달력에 놓인 달의 자리. 머리글과 주의 높이가 모두 같아서 놓아 보지 않아도 셀 수 있다. 높이는 달력의 위에서 잰다.
nonisolated struct CalendarLayout: Equatable {
    /// 칸과 화면 끝 사이.
    static let side: CGFloat = 12
    /// 첫 주에 있는 오늘의 물방울이 요일에 닿지 않게 비운다.
    private static let topRoom: CGFloat = 4

    let calendar: PhotoCalendar
    /// 칸 하나의 크기.
    let cell: CGSize
    private let header: CGFloat
    /// 달마다 위쪽 끝.
    private let tops: [CGFloat]
    let height: CGFloat

    init(calendar: PhotoCalendar, width: CGFloat, header: CGFloat) {
        let side = max((width - Self.side * 2) / 7, 1)
        // 넓은 화면에서는 한 달이 화면에 들어오게 낮춘다.
        let cell = CGSize(width: side, height: side / (width >= Columns.wideWindow ? 1.3 : 0.94))
        var tops: [CGFloat] = []
        var next = Self.topRoom
        for (index, month) in calendar.months.enumerated() {
            tops.append(next)
            next += (index == 0 ? 0 : header) + CGFloat(month.weeks) * cell.height
        }
        self.calendar = calendar
        self.cell = cell
        self.header = header
        self.tops = tops
        height = next
    }

    /// 가장 최근 달이 화면의 아래에 닿게 넘길 만큼. 한 화면이 되지 않으면 0 이다.
    func end(in viewport: CGFloat) -> CGFloat { max(height - viewport, 0) }

    func top(ofMonth month: Int) -> CGFloat { tops[month] }

    /// 맨 위에 놓이는 달의 이름은 화면의 제목이 대신하므로 머리글이 없다.
    func header(ofMonth month: Int) -> CGFloat { month == 0 ? 0 : header }

    /// 그 높이에 있는 달.
    func month(at y: CGFloat) -> Int { max(tops.firstPlace { $0 > y } - 1, 0) }

    /// [offset] 만큼 넘겼을 때 맨 위에 보이는 주.
    func hold(at offset: CGFloat) -> HeldWeek {
        let month = month(at: offset)
        let below = offset - tops[month] - header(ofMonth: month)
        return HeldWeek(
            month: Day(calendar.months[month].start, in: calendar.calendar),
            weeks: max(below, 0) / cell.height,
            y: max(-below, 0)
        )
    }

    /// 잡은 주가 제 높이에 오게 넘길 만큼. 그 달이 없어졌으면 그보다 앞선 가장 가까운 달에 둔다.
    func offset(for held: HeldWeek) -> CGFloat {
        let start = held.month.start(in: calendar.calendar)
        let month = max(calendar.months.firstPlace { $0.start > start } - 1, 0)
        return tops[month] + header(ofMonth: month) + held.weeks * cell.height - held.y
    }
}

/// 다시 놓아도 같은 높이에 있어야 하는 곳. [month] 의 첫 주에서 [weeks] 주만큼 내려온 곳이 화면의 [y] 에 있었다.
nonisolated struct HeldWeek: Codable, Equatable {
    let month: Day
    let weeks: CGFloat
    let y: CGFloat
}
