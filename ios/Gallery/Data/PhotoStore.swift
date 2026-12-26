import SwiftUI

/// 여러 화면이 나눠 쓰는 사진의 목록. 사진을 볼 수 있는 동안에만 있다.
@Observable final class PhotoStore {
    /// 아직 읽지 못했으면 nil 이다.
    private(set) var calendar: PhotoCalendar? { didSet { favorites = calendar.map(Self.favorites) } }
    /// 별을 준 사진.
    private(set) var favorites: PhotosByDay?
    var photos: PhotosByDay? { calendar?.photos }
    /// 여기서 지웠고 아직 목록을 다시 읽지 않은 사진.
    @ObservationIgnored private var deleted: Set<Photo.ID> = []

    func follow(_ library: any PhotoLibrary) async {
        await library.followChanges { await self.read(library) }
    }

    /// 지운 사진을 다시 읽기를 기다리지 않고 뺀다. 사진이 많으면 읽는 데 걸려 지운 사진이 남아 보인다.
    func remove(_ photos: Set<Photo.ID>) {
        deleted.formUnion(photos)
        calendar = calendar?.without(photos)
    }

    /// 지운 뒤에 읽기 시작한 목록이 오면 지운 것을 잊는다. 사진 앱에서 되돌리면 다시 보여야 한다.
    private func read(_ library: any PhotoLibrary) async {
        let known = deleted
        var latest = await Self.calendar(of: library.photos())
        deleted.subtract(known)
        if !deleted.isEmpty { latest = latest.without(deleted) }
        if latest != calendar { calendar = latest }
    }

    private static func favorites(in calendar: PhotoCalendar) -> PhotosByDay {
        PhotosByDay(calendar.photos.photos.filter(\.isFavorite), now: calendar.photos.today, calendar: calendar.calendar)
    }

    @concurrent private static func calendar(of photos: [Photo]) async -> PhotoCalendar {
        let calendar = Calendar.current
        return PhotoCalendar(PhotosByDay(photos, calendar: calendar), calendar: calendar)
    }
}

extension PhotoCalendar {
    fileprivate func without(_ gone: Set<Photo.ID>) -> PhotoCalendar {
        PhotoCalendar(photos.without(gone, calendar: calendar), calendar: calendar)
    }
}

/// 날과 달을 나누는 법이 바뀌었다고 iOS 가 알리는 것. 자정, 시간대, 지역과 한 주의 첫 요일이다.
private nonisolated let clockChanges = [
    UIApplication.significantTimeChangeNotification, .NSSystemTimeZoneDidChange, NSLocale.currentLocaleDidChangeNotification,
]

extension PhotoLibrary {
    /// 처음 읽고, 라이브러리나 [clockChanges] 가 바뀔 때마다 다시 읽는다.
    /// 한 번에 하나씩만 읽는다. 겹쳐 읽으면 늦게 끝난 옛 목록이 남을 수 있다.
    func followChanges(_ read: () async -> Void) async {
        let (signals, signal) = AsyncStream<Void>.makeStream(bufferingPolicy: .bufferingNewest(1))
        let changes = changes
        async let photos: Void = { for await _ in changes { signal.yield() } }()
        async let clock: Void = withTaskGroup { group in
            for name in clockChanges {
                group.addTask {
                    for await _ in NotificationCenter.default.notifications(named: name).map({ _ in }) { signal.yield() }
                }
            }
        }
        await read()
        for await _ in signals { await read() }
        _ = await (photos, clock)
    }
}
