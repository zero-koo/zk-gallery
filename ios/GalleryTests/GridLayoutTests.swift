import Foundation
import Testing

@testable import Gallery

/// 네 열이고 칸은 80 이다. 20일에 6장(두 줄), 10일에 1장, 5일에 4장이 있다.
struct GridLayoutTests {
    private let layout = GridLayout(photos: .days([20: 6, 10: 1, 5: 4]), columns: 4, width: 52 + 12 + 80 * 4 + 2 * 3)

    @Test func placesEachDayBelowTheOneBefore() {
        #expect(layout.cell == 80)
        #expect((0..<3).map(layout.top(ofDay:)) == [0, 174, 266])
        #expect((0..<3).map(layout.height(ofDay:)) == [162, 80, 80])
        #expect(layout.height == 346.0)
        #expect(layout.origin(of: 0) == CGPoint(x: 52, y: 0))
        #expect(layout.origin(of: 5) == CGPoint(x: 52 + 82, y: 82))
        #expect(layout.origin(of: 7) == CGPoint(x: 52, y: 266))
    }

    @Test func findsTheRowAtAHeight() {
        #expect([-50, 0, 80, 81, 161].map { layout.firstPhoto(at: $0) } == [0, 0, 4, 4, 4])
        // 날 사이는 아래의 날이다.
        #expect([165, 174, 260, 900].map { layout.firstPhoto(at: $0) } == [6, 6, 7, 7])
        #expect([165, 260].map(layout.day(at:)) == [1, 2])
    }

    @Test func givesOnlyThePhotosBetweenTwoHeights() {
        #expect(layout.photos(from: 0, to: 50) == 0..<4)
        #expect(layout.photos(from: 100, to: 200) == 4..<7)
        #expect(layout.photos(from: -500, to: 5000) == 0..<11)
    }

    @Test func picksTheLastPhotoInTheEmptyEndOfARow() {
        #expect(layout.photo(at: CGPoint(x: 370, y: 120)) == 5)
        #expect(layout.photo(at: CGPoint(x: 0, y: 200)) == 6)
    }

    @Test func findsOnlyThePhotoUnderAPoint() {
        #expect(layout.photo(under: CGPoint(x: 53, y: 1)) == 0)
        #expect(layout.photo(under: CGPoint(x: 140, y: 120)) == 5)
        // 날짜, 칸 사이, 덜 찬 줄의 빈 끝, 날 사이.
        for point in [CGPoint(x: 20, y: 40), CGPoint(x: 133, y: 40), CGPoint(x: 370, y: 120), CGPoint(x: 60, y: 168)] {
            #expect(layout.photo(under: point) == nil)
        }
    }

    @Test(arguments: [(2, 395.2), (3, 143.73), (6, 1.6)]) func keepsThePhotoAtItsHeightWithOtherColumns(columns: Int, expected: CGFloat)
        throws
    {
        let held = layout.hold(at: CGPoint(x: 60, y: 30), offset: 100)
        let next = GridLayout(photos: layout.photos, columns: columns, width: 390)
        let offset = try #require(next.offset(for: held))

        #expect(held.photo.id == "20-1")
        #expect(abs(offset - expected) < 0.01)
    }

    @Test func keepsThePhotoWhenNewerOnesAreAdded() {
        let held = layout.hold(at: CGPoint(x: 52, y: 0), offset: 180)
        let next = GridLayout(photos: .days([25: 9, 20: 6, 10: 1, 5: 4]), columns: 4, width: 390)

        #expect(next.offset(for: held) == 436.0)
    }

    @Test func putsTheNextPhotoThereWhenTheHeldOneIsGone() {
        let held = layout.hold(at: CGPoint(x: 52, y: 0), offset: 180)
        let next = GridLayout(photos: .days([20: 6, 5: 4]), columns: 4, width: 390)

        #expect(next.offset(for: held) == 180.0)
        #expect(GridLayout(photos: .days([20: 6]), columns: 4, width: 390).offset(for: held) == 88.0)
    }

    @Test func roundsOnlyTheOuterCornersOfADay() {
        func corners(_ index: Int, of count: Int) -> [Bool] {
            let corners = DayCorners(index: index, count: count, columns: 4)
            return [corners.topLeading, corners.topTrailing, corners.bottomLeading, corners.bottomTrailing]
        }
        #expect(corners(0, of: 6) == [true, false, false, false])
        #expect(corners(3, of: 6) == [false, true, false, false])
        #expect(corners(4, of: 6) == [false, false, true, false])
        // 덜 찬 줄의 끝은 각지다.
        #expect(corners(5, of: 6) == [false, false, false, false])
        #expect(corners(7, of: 8) == [false, false, false, true])
        #expect(corners(0, of: 1) == [true, false, true, false])
    }
}

struct ColumnsTests {
    @Test(arguments: [(1.1, 4), (0.9, 4), (1.2, 3), (1.4, 3), (2.0, 2), (3.0, 2), (0.8, 6), (0.25, 6)])
    func followsThePinch(scale: CGFloat, expected: Int) {
        #expect(Columns.after(pinch: scale, from: 4, choices: Columns.choices(isWide: false)) == expected)
    }

    @Test func offersEightOnlyInAWideWindow() {
        #expect(Columns.after(pinch: 0.7, from: 6, choices: Columns.choices(isWide: true)) == 8)
        #expect(Columns.after(pinch: 0.7, from: 6, choices: Columns.choices(isWide: false)) == 6)
    }
}

struct DateLabelSizeTests {
    @Test func growsWithTheTextOnlyWhileItFits() {
        let normal = DateLabelSize(cell: 84, textScale: 1, widest: 32)
        #expect((normal.number, normal.name, normal.gap) == (30, 12, 8))

        for cell in [40, 54, 84, 200] as [CGFloat] {
            let largest = DateLabelSize(cell: cell, textScale: 3.1, widest: 32)
            #expect(largest.height <= cell + 0.01)
            #expect(largest.gap >= -0.01)
            #expect(largest.number / 30 * 32 <= 48.01)
        }
    }
}

extension PhotosByDay {
    /// 날마다 사진의 수. 열쇠는 「날-순서」 이고 순서가 큰 것이 최근이다.
    static func days(_ counts: [Int: Int]) -> PhotosByDay {
        let photos = counts.flatMap { day, count in
            (0..<count).map { index in
                Photo(
                    id: "\(day)-\(index)", taken: .at(day: day).addingTimeInterval(Double(index)), modified: nil, isFavorite: false,
                    size: CGSize(width: 400, height: 300))
            }
        }
        return PhotosByDay(photos, now: .at(day: 28), calendar: .test)
    }
}
