import Foundation

/// 시간대나 역법과 상관없는 날짜 하나. 보는 중에 설정이 바뀌어도 같은 날을 가리킨다.
nonisolated struct Day: Codable, Hashable, Sendable {
    private let parts: DateComponents

    init(_ date: Date, in calendar: Calendar) {
        parts = Self.gregorian(calendar.timeZone).dateComponents([.era, .year, .month, .day], from: date)
    }

    func start(in calendar: Calendar) -> Date {
        // 날짜에서 뽑은 해, 달, 날이라 늘 날짜가 된다.
        calendar.startOfDay(for: Self.gregorian(calendar.timeZone).date(from: parts)!)
    }

    private static func gregorian(_ zone: TimeZone) -> Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return calendar
    }
}

/// 달마다, 날마다 나눈 사진. 오래된 달부터 놓는다. 앞날의 사진은 격자와 달리 제 날짜에 둔다.
nonisolated struct PhotoCalendar: Equatable, Sendable {
    struct Month: Equatable, Sendable {
        /// 그달이 시작하는 때.
        let start: Date
        /// 첫 주에서 1일 앞의 빈칸.
        let blanks: Int
        let length: Int
        /// 사진이 있는 날의 숫자와 그날의 사진. `PhotosByDay.photos` 의 자리다.
        let days: [Int: Range<Int>]

        var weeks: Int { (blanks + length + 6) / 7 }
        var photoCount: Int { days.values.reduce(0) { $0 + $1.count } }

        /// 이달의 날이 아닌 칸은 nil 이다.
        func day(week: Int, column: Int) -> Int? {
            let day = week * 7 + column - blanks + 1
            return 1...length ~= day ? day : nil
        }
    }

    let photos: PhotosByDay
    let calendar: Calendar
    /// 가장 오래된 사진의 달부터 이번 달까지 빠짐없이 있다. 앞날의 달은 사진이 있는 것만 있다.
    /// 시계가 틀린 사진 한 장 때문에 빈 달 수백 개가 맨 아래에 놓이지 않게 한다.
    let months: [Month]

    init(_ photos: PhotosByDay, calendar: Calendar = .current) {
        let all = photos.photos
        var days: [Date: [Int: Range<Int>]] = [:]
        var first = 0
        while first < all.count {
            let date = calendar.startOfDay(for: all[first].taken)
            let end = all[first...].firstIndex { $0.taken < date } ?? all.count
            days[calendar.startOfMonth(for: date), default: [:]][calendar.component(.day, from: date)] = first..<end
            first = end
        }
        let thisMonth = calendar.startOfMonth(for: photos.today)
        let oldest = days.keys.min() ?? thisMonth
        let ahead = days.keys.filter { $0 > thisMonth }.sorted()
        let past = sequence(first: thisMonth) { calendar.startOfMonth(for: $0.addingTimeInterval(-1)) }
            .prefix { $0 == thisMonth || $0 >= oldest }
        self.photos = photos
        self.calendar = calendar
        months = (past.reversed() + ahead).map { start in
            Month(
                start: start,
                blanks: (calendar.component(.weekday, from: start) - calendar.firstWeekday + 7) % 7,
                length: calendar.range(of: .day, in: .month, for: start)?.count ?? 0,
                days: days[start] ?? [:]
            )
        }
    }

    /// 그날의 사진만 담은 목록. 달력의 칸과 같은 데서 읽어 장수가 늘 같다.
    func photos(on day: Day) -> PhotosByDay {
        let date = day.start(in: calendar)
        let month = calendar.startOfMonth(for: date)
        let range = months.first { $0.start == month }?.days[calendar.component(.day, from: date)]
        return PhotosByDay(Array(photos.photos[range ?? 0..<0]), now: photos.today, calendar: calendar)
    }
}

extension Calendar {
    fileprivate nonisolated func startOfMonth(for date: Date) -> Date {
        dateInterval(of: .month, for: date)!.start
    }
}
