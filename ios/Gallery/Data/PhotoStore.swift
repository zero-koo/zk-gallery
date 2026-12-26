import SwiftUI

/// 여러 화면이 나눠 쓰는 사진의 목록. 사진을 볼 수 있는 동안에만 있다.
@Observable final class PhotoStore {
    /// 아직 읽지 못했으면 nil 이다.
    private(set) var calendar: PhotoCalendar?
    var photos: PhotosByDay? { calendar?.photos }

    /// 날과 달을 나누는 법이 바뀌었다고 iOS 가 알리는 것. 자정, 시간대, 지역과 한 주의 첫 요일이다.
    private nonisolated static let clockChanges = [
        UIApplication.significantTimeChangeNotification, .NSSystemTimeZoneDidChange, NSLocale.currentLocaleDidChangeNotification,
    ]

    /// 처음 읽고, 라이브러리나 [clockChanges] 가 바뀔 때마다 다시 읽는다.
    /// 한 번에 하나씩만 읽는다. 겹쳐 읽으면 늦게 끝난 옛 목록이 남을 수 있다.
    func follow(_ library: any PhotoLibrary) async {
        let (signals, signal) = AsyncStream<Void>.makeStream(bufferingPolicy: .bufferingNewest(1))
        let changes = library.changes
        async let photos: Void = { for await _ in changes { signal.yield() } }()
        async let clock: Void = withTaskGroup { group in
            for name in Self.clockChanges {
                group.addTask {
                    for await _ in NotificationCenter.default.notifications(named: name).map({ _ in }) { signal.yield() }
                }
            }
        }
        await read(library)
        for await _ in signals { await read(library) }
        _ = await (photos, clock)
    }

    private func read(_ library: any PhotoLibrary) async {
        let latest = await Self.calendar(of: library.photos())
        if latest != calendar { calendar = latest }
    }

    @concurrent private static func calendar(of photos: [Photo]) async -> PhotoCalendar {
        let calendar = Calendar.current
        return PhotoCalendar(PhotosByDay(photos, calendar: calendar), calendar: calendar)
    }
}
