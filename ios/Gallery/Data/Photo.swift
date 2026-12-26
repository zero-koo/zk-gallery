import Foundation

/// 목록에 담는 사진 한 장. 파일은 읽지 않는다.
nonisolated struct Photo: ViewedPhoto {
    let id: String
    /// 날을 정하는 때. 찍은 때가 없으면 라이브러리에 더한 때다.
    let taken: Date
    /// 사진이 바뀌면 그림도 다시 받아야 한다. 별만 바뀌어도 달라진다.
    let modified: Date?
    let isFavorite: Bool
    /// 바로 세운 너비와 높이. 픽셀이다.
    let size: CGSize
}

/// 같은 날의 사진. [photos] 는 `PhotosByDay.photos` 의 자리다.
nonisolated struct PhotoDay: Equatable, Sendable {
    /// 그날이 시작하는 때.
    let date: Date
    let photos: Range<Int>
}

/// 최근 것부터 놓고 날마다 묶은 모든 사진. 격자, 달력, 지도, 즐겨찾기가 나눠 쓴다.
nonisolated struct PhotosByDay: Equatable, Sendable {
    let photos: [Photo]
    let days: [PhotoDay]
    let today: Date

    /// 앞날의 사진은 오늘의 맨 앞에 둔다.
    init(_ unordered: [Photo], now: Date = .now, calendar: Calendar = .current) {
        let photos = unordered.sorted { ($0.taken, $0.id) > ($1.taken, $1.id) }
        let today = calendar.startOfDay(for: now)
        var days: [PhotoDay] = []
        var first = 0
        while first < photos.count {
            let date = min(calendar.startOfDay(for: photos[first].taken), today)
            // 사진마다 날을 셈하면 느리다. 최근 것부터 놓여 있으니 그날이 시작한 때와 견주면 된다.
            let end = photos[first...].firstIndex { $0.taken < date } ?? photos.count
            days.append(PhotoDay(date: date, photos: first..<end))
            first = end
        }
        self.photos = photos
        self.days = days
        self.today = today
    }

    func without(_ gone: Set<Photo.ID>, calendar: Calendar = .current) -> PhotosByDay {
        PhotosByDay(photos.filter { !gone.contains($0.id) }, now: today, calendar: calendar)
    }

    func place(of id: Photo.ID) -> Int? {
        photos.firstIndex { $0.id == id }
    }

    func day(of photo: Int) -> Int {
        days.firstPlace { $0.photos.lowerBound > photo } - 1
    }
}

extension Array {
    /// 차례로 놓인 것 가운데 [isAfter] 가 처음으로 참인 자리.
    nonisolated func firstPlace(where isAfter: (Element) -> Bool) -> Int {
        var (low, high) = (0, count)
        while low < high {
            let middle = (low + high) / 2
            if isAfter(self[middle]) { high = middle } else { low = middle + 1 }
        }
        return low
    }
}
