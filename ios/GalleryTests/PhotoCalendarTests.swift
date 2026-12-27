import Foundation
import Testing

@testable import Gallery

struct PhotoCalendarTests {
    @Test func putsEveryMonthFromThisOneToTheOldestEvenWithoutPhotos() {
        let calendar = PhotoCalendar(["2026-03-31 23:59", "2026-03-31 00:00", "2025-12-25 09:00"], now: "2026-05-05 12:00")

        #expect(calendar.months.map(\.name) == ["2025-12", "2026-01", "2026-02", "2026-03", "2026-04", "2026-05"])
        #expect(calendar.months.map(\.photoCount) == [1, 0, 0, 2, 0, 0])
        #expect(calendar.months[3].days == [31: 0..<2])
        #expect(calendar.months[0].days == [25: 2..<3])
    }

    @Test func hasOnlyThisMonthWithoutPhotos() {
        let calendar = PhotoCalendar([], now: "2026-05-05 12:00")

        #expect(calendar.months.map(\.name) == ["2026-05"])
        #expect(calendar.months[0].days.isEmpty)
    }

    @Test func putsFuturePhotosOnTheirOwnDayWithoutTheEmptyMonthsBefore() {
        let calendar = PhotoCalendar(["2031-01-02 08:00", "2026-05-09 08:00", "2026-05-05 08:00"], now: "2026-05-05 12:00")

        #expect(calendar.months.map(\.name) == ["2026-05", "2031-01"])
        #expect(calendar.months[0].days == [9: 1..<2, 5: 2..<3])
        #expect(calendar.names(on: "2031-01-02 00:00") == ["2031-01-02 08:00"])
        // 달력에 없는 앞날의 달이다.
        #expect(calendar.names(on: "2030-05-09 00:00").isEmpty)
    }

    @Test func startsTheWeekOnTheDayOfTheRegion() {
        // 2026년 5월 1일은 금요일이다.
        let fromSunday = PhotoCalendar([], now: "2026-05-05 12:00", firstWeekday: 1).months[0]
        #expect((0..<7).map { fromSunday.day(week: 0, column: $0) } == [nil, nil, nil, nil, nil, 1, 2])
        #expect(fromSunday.weeks == 6)
        #expect((0..<7).map { fromSunday.day(week: 5, column: $0) } == [31, nil, nil, nil, nil, nil, nil])

        let fromMonday = PhotoCalendar([], now: "2026-05-05 12:00", firstWeekday: 2).months[0]
        #expect((0..<7).map { fromMonday.day(week: 0, column: $0) } == [nil, nil, nil, nil, 1, 2, 3])
        #expect(fromMonday.weeks == 5)
    }

    @Test func splitsAgainInAnotherTimeZoneAndKeepsTheOpenedDay() {
        // 서울의 5월 1일 새벽은 뉴욕의 4월 30일 낮이다.
        let photos = ["2026-05-01 03:00", "2026-04-30 09:00"]
        let seoul = PhotoCalendar(photos, now: "2026-05-01 04:00", zone: "Asia/Seoul", takenIn: "Asia/Seoul")
        #expect(seoul.months.map(\.name) == ["2026-04", "2026-05"])
        #expect(seoul.months.map(\.days) == [[30: 1..<2], [1: 0..<1]])

        let newYork = PhotoCalendar(photos, now: "2026-05-01 04:00", zone: "America/New_York", takenIn: "Asia/Seoul")
        #expect(newYork.months.map(\.name) == ["2026-04"])
        #expect(newYork.months[0].days == [30: 0..<1, 29: 1..<2])

        let opened = Day(seoul.months[0].start.addingTimeInterval(29 * 86400), in: seoul.calendar)
        #expect(seoul.photos(on: opened).photos.map(\.id) == ["2026-04-30 09:00"])
        #expect(newYork.photos(on: opened).photos.map(\.id) == ["2026-05-01 03:00"])
    }

    @Test func movesTodayAndThisMonthAtMidnight() {
        let before = PhotoCalendar(["2026-05-31 23:00"], now: "2026-05-31 23:59")
        let after = PhotoCalendar(["2026-05-31 23:00"], now: "2026-06-01 00:00")

        #expect(before.months.map(\.name) == ["2026-05"])
        #expect(after.months.map(\.name) == ["2026-05", "2026-06"])
        #expect(after.photos.today == after.months[1].start)
        #expect(after.months[0].days == before.months[0].days)
    }

    @Test func aDayStaysTheSameInAnotherCalendar() {
        var buddhist = Calendar(identifier: .buddhist)
        buddhist.timeZone = .gmt
        var gregorian = Calendar(identifier: .gregorian)
        gregorian.timeZone = .gmt
        let noon = Date.at("2026-05-05 12:00", "GMT")
        #expect(Day(noon, in: gregorian).start(in: buddhist) == .at("2026-05-05 00:00", "GMT"))
        #expect(Day(noon, in: gregorian) == Day(noon, in: buddhist))
    }

    /// 뉴욕에서 3월 8일은 23시간, 11월 1일은 25시간이다.
    @Test(arguments: ["2026-03-08", "2026-11-01"]) func keepsTheWholeDayWhenTheClocksChange(day: String) {
        let photos = ["\(day) 23:59", "\(day) 00:00"]
        let calendar = PhotoCalendar(photos, now: "2026-12-05 12:00", zone: "America/New_York", takenIn: "America/New_York")

        #expect(calendar.months.flatMap(\.days.values) == [0..<2])
    }
}

struct CalendarLayoutTests {
    /// 3월과 4월은 다섯 주, 5월은 여섯 주다. 칸은 47 x 50 이다.
    private let layout = CalendarLayout(calendar: .spring(now: "2026-05-05 12:00"), width: 47 * 7 + 24, header: 60)

    @Test func placesMonthsWithoutAHeaderOnTheFirst() {
        #expect(layout.cell == CGSize(width: 47, height: 50))
        #expect((0..<3).map(layout.top(ofMonth:)) == [4, 254, 564])
        #expect(layout.height == 924)
        #expect([-50, 0, 253, 254, 563, 5000].map { layout.month(at: $0) } == [0, 0, 0, 1, 1, 2])
    }

    @Test(arguments: [40, 290, 310, 400, 700] as [CGFloat]) func keepsTheWeekAtTheTopOnAWiderScreenAndBack(offset: CGFloat) {
        let wide = CalendarLayout(calendar: layout.calendar, width: 800, header: 60)
        let held = layout.hold(at: offset)

        let there = wide.hold(at: wide.offset(for: held))
        #expect(there.month == held.month)
        #expect(abs(there.weeks - held.weeks) < 0.01 && abs(there.y - held.y) < 0.01)
        #expect(abs(layout.offset(for: held) - offset) < 0.01)
    }

    @Test func endsWithTheNewestMonthAtTheBottom() {
        #expect(layout.end(in: 600) == 324)
        #expect(layout.end(in: 2000) == 0)
    }

    @Test func keepsTheWeekWhenMonthsComeAboveAndBelow() {
        let photos = PhotoCalendar(["2026-02-02 09:00"], now: "2026-06-01 00:00")
        let new = CalendarLayout(calendar: photos, width: 47 * 7 + 24, header: 60)
        // 4월의 셋째 주. 2월은 네 주이고 3월에 머리글이 생긴다.
        #expect(new.offset(for: layout.hold(at: 414)) == 674.0)
    }

    @Test func goesToTheOldestMonthWhenTheHeldOneIsGone() {
        let left = PhotoCalendar(["2026-04-02 09:00"], now: "2026-05-05 12:00")
        let new = CalendarLayout(calendar: left, width: 47 * 7 + 24, header: 60)
        // 3월의 셋째 주를 보고 있었으니 4월의 셋째 주로 간다.
        #expect(new.offset(for: layout.hold(at: 110)) == 110.0)
    }

    @Test func goesToTheMonthBeforeWhenAFutureOneIsGone() {
        let ahead = CalendarLayout(
            calendar: PhotoCalendar(["2031-01-02 08:00", "2026-03-02 09:00"], now: "2026-05-05 12:00"), width: 47 * 7 + 24, header: 60)
        // 2031년 1월의 첫 주를 보고 있었으니 5월의 첫 주로 간다.
        #expect(layout.offset(for: ahead.hold(at: 984)) == 624.0)
    }
}

extension PhotoCalendar {
    fileprivate static func spring(now: String) -> PhotoCalendar { PhotoCalendar(["2026-03-02 09:00"], now: now) }

    /// 찍은 때는 [takenIn] 의 시계로 적고, 그것이 사진의 이름이다.
    fileprivate init(_ taken: [String], now: String, zone: String = "GMT", takenIn: String = "GMT", firstWeekday: Int = 1) {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: zone)!
        calendar.firstWeekday = firstWeekday
        let photos = taken.map { Photo(id: $0, taken: .at($0, takenIn), modified: nil, isFavorite: false, size: .zero) }
        self.init(PhotosByDay(photos, now: .at(now, takenIn), calendar: calendar), calendar: calendar)
    }

    fileprivate func names(on day: String) -> [Photo.ID] {
        photos(on: Day(.at(day, "GMT"), in: calendar)).photos.map(\.id)
    }
}

extension PhotoCalendar.Month {
    fileprivate var name: String {
        // 달의 가운데는 어느 시간대에서 나눴든 같은 달이다.
        let middle = start.addingTimeInterval(14 * 86400)
        return middle.formatted(.iso8601.year().month())
    }
}

extension Date {
    fileprivate static func at(_ clock: String, _ zone: String) -> Date {
        let format = Date.ParseStrategy(
            format:
                "\(year: .defaultDigits)-\(month: .twoDigits)-\(day: .twoDigits) \(hour: .twoDigits(clock: .twentyFourHour, hourCycle: .zeroBased)):\(minute: .twoDigits)",
            timeZone: TimeZone(identifier: zone)!)
        return try! Date(clock, strategy: format)
    }
}
