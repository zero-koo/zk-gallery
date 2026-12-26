import CoreGraphics

/// 격자에 놓인 사진의 자리. 칸과 틈의 높이가 정해져 있어 놓아 보지 않아도 셀 수 있다. 높이는 첫 줄의 위에서 잰다.
/// 사진이 한 장은 있어야 한다.
nonisolated struct GridLayout: Equatable {
    /// 날짜가 서는 너비.
    static let rail: CGFloat = 52
    /// 사진과 화면 끝 사이.
    static let side: CGFloat = 12
    /// 사진 사이.
    static let gap: CGFloat = 2
    /// 날과 날 사이.
    static let dayGap: CGFloat = 12

    let photos: PhotosByDay
    let columns: Int
    /// 첫 열의 왼쪽.
    let leading: CGFloat
    /// 칸의 한 변.
    let cell: CGFloat
    /// 날마다 첫 줄의 위.
    private let tops: [CGFloat]
    let height: CGFloat

    private var row: CGFloat { cell + Self.gap }

    /// 하루뿐인 격자는 날짜가 제목이라 날짜가 설 자리를 비우지 않는다.
    init(photos: PhotosByDay, columns: Int, width: CGFloat, showsDates: Bool = true) {
        let leading = showsDates ? Self.rail : Self.side
        let room = width - leading - Self.side - Self.gap * CGFloat(columns - 1)
        let cell = max(room / CGFloat(columns), 1)
        var tops: [CGFloat] = []
        var next: CGFloat = 0
        for day in photos.days {
            tops.append(next)
            let rows = (day.photos.count + columns - 1) / columns
            next += CGFloat(rows) * (cell + Self.gap) - Self.gap + Self.dayGap
        }
        self.photos = photos
        self.columns = columns
        self.leading = leading
        self.cell = cell
        self.tops = tops
        height = next - Self.dayGap
    }

    func top(ofDay day: Int) -> CGFloat { tops[day] }

    func height(ofDay day: Int) -> CGFloat {
        (day + 1 < tops.count ? tops[day + 1] - Self.dayGap : height) - tops[day]
    }

    func origin(of photo: Int) -> CGPoint {
        let day = photos.day(of: photo)
        let (rows, column) = (photo - photos.days[day].photos.lowerBound).quotientAndRemainder(dividingBy: columns)
        return CGPoint(x: leading + CGFloat(column) * row, y: tops[day] + CGFloat(rows) * row)
    }

    /// 그 높이에 있는 날. 틈이면 그 아래의 날이다.
    func day(at y: CGFloat) -> Int {
        let day = max(tops.firstPlace { $0 > y } - 1, 0)
        return day + 1 < tops.count && y >= tops[day] + height(ofDay: day) ? day + 1 : day
    }

    /// 그 높이에 걸친 줄의 첫 사진. 틈이면 그 아래의 줄이다.
    func firstPhoto(at y: CGFloat) -> Int {
        let day = day(at: y)
        let inDay = photos.days[day].photos
        // 사진 사이의 틈은 아래 줄에 든다.
        let rows = Int(((y - tops[day] + Self.gap) / row).rounded(.down))
        return inDay.lowerBound + min(max(rows, 0), (inDay.count - 1) / columns) * columns
    }

    /// 두 높이 사이에 조금이라도 걸친 사진.
    func photos(from top: CGFloat, to bottom: CGFloat) -> Range<Int> {
        let last = firstPhoto(at: bottom)
        let end = min(last + columns, photos.days[photos.day(of: last)].photos.upperBound)
        return firstPhoto(at: top)..<end
    }

    /// 그 점에 가장 가까운 사진. 줄부터 고른다. 덜 찬 줄의 빈 끝에서는 그 줄의 마지막 사진이다.
    func photo(at point: CGPoint) -> Int {
        let first = firstPhoto(at: point.y)
        let column = min(max(Int((point.x - leading) / row), 0), columns - 1)
        return min(first + column, photos.days[photos.day(of: first)].photos.upperBound - 1)
    }
}

/// 다시 놓아도 같은 높이에 있어야 하는 사진. 그 위에서 높이의 [part] 만큼 내려온 곳이 화면의 [y] 에 있었다.
nonisolated struct HeldPhoto: Equatable {
    let photo: Photo.ID
    let y: CGFloat
    let part: CGFloat
}

extension GridLayout {
    /// [offset] 만큼 넘겼을 때 화면의 [point] 에 있는 사진. 틈이면 사진의 가까운 끝을 잡는다.
    nonisolated func hold(at point: CGPoint, offset: CGFloat) -> HeldPhoto {
        let photo = photo(at: CGPoint(x: point.x, y: offset + point.y))
        let top = origin(of: photo).y
        let y = min(max(offset + point.y, top), top + cell)
        return HeldPhoto(photo: photos.photos[photo].id, y: y - offset, part: (y - top) / cell)
    }

    /// 잡은 사진이 제 높이에 오게 넘길 만큼. 그 사이에 지워졌으면 [old] 에서 그다음에 있던 사진을 대신 둔다.
    nonisolated func offset(for held: HeldPhoto, in old: PhotosByDay) -> CGFloat? {
        guard let photo = photos.place(of: held.photo) ?? successor(of: held.photo, in: old) else { return nil }
        return origin(of: photo).y + held.part * cell - held.y
    }

    /// 지워진 사진의 다음에 있던 것 가운데 남은 첫 사진. 없으면 그 앞의 것이다.
    nonisolated private func successor(of id: Photo.ID, in old: PhotosByDay) -> Int? {
        guard let from = old.place(of: id) else { return nil }
        let new = photos.photos
        let places = Dictionary(uniqueKeysWithValues: zip(new.lazy.map(\.id), new.indices))
        return old.photos[from...].lazy.compactMap { places[$0.id] }.first
            ?? old.photos[..<from].reversed().lazy.compactMap { places[$0.id] }.first
    }
}
