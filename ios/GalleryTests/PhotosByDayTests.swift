import Foundation
import Testing

@testable import Gallery

struct PhotosByDayTests {
    @Test func groupsByDayFromTheNewest() {
        let unordered: [Photo] = [.taken(day: 1, hour: 23), .taken(day: 3, hour: 0), .taken(day: 3, hour: 9)]
        let photos = PhotosByDay(unordered, now: .at(day: 5), calendar: .test)

        #expect(photos.photos.map(\.id) == ["3-9", "3-0", "1-23"])
        #expect(photos.days == [PhotoDay(date: .at(day: 3), photos: 0..<2), PhotoDay(date: .at(day: 1), photos: 2..<3)])
        #expect((0..<3).map(photos.day(of:)) == [0, 0, 1])
    }

    @Test func putsPhotosFromTheFutureFirstInToday() {
        let photos = PhotosByDay([.taken(day: 5, hour: 8), .taken(day: 9, hour: 1)], now: .at(day: 5, hour: 12), calendar: .test)

        #expect(photos.photos.map(\.id) == ["9-1", "5-8"])
        #expect(photos.days == [PhotoDay(date: .at(day: 5), photos: 0..<2)])
    }

    @Test func splitsDaysInTheGivenTimeZone() {
        var newYork = Calendar.test
        newYork.timeZone = .init(identifier: "America/New_York")!

        #expect(PhotosByDay([.taken(day: 3, hour: 2), .taken(day: 3, hour: 9)], now: .at(day: 5), calendar: newYork).days.count == 2)
    }
}

extension Calendar {
    nonisolated static let test: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .gmt
        return calendar
    }()
}

extension Date {
    nonisolated static func at(day: Int, hour: Int = 0) -> Date {
        Calendar.test.date(from: DateComponents(year: 2026, month: 5, day: day, hour: hour))!
    }
}

extension Photo {
    static func taken(day: Int, hour: Int) -> Photo {
        Photo(
            id: "\(day)-\(hour)", taken: .at(day: day, hour: hour), modified: nil, isFavorite: false, size: CGSize(width: 400, height: 300))
    }
}
