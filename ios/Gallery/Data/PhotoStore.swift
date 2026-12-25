import SwiftUI

/// 여러 화면이 나눠 쓰는 사진의 목록. 사진을 볼 수 있는 동안에만 있다.
@Observable final class PhotoStore {
    /// 아직 읽지 못했으면 nil 이다.
    private(set) var photos: PhotosByDay?

    /// 처음 읽고, 라이브러리가 바뀔 때마다 다시 읽는다.
    func follow(_ library: any PhotoLibrary) async {
        let changes = library.changes
        await read(library)
        for await _ in changes { await read(library) }
    }

    /// 자정이 지나거나 시간대가 바뀌면 날을 다시 나눈다.
    func followClock(_ library: any PhotoLibrary) async {
        let changes = NotificationCenter.default.notifications(named: UIApplication.significantTimeChangeNotification)
        for await _ in changes.map({ _ in }) { await read(library) }
    }

    private func read(_ library: any PhotoLibrary) async {
        let latest = await Self.byDay(library.photos())
        if latest != photos { photos = latest }
    }

    @concurrent private static func byDay(_ photos: [Photo]) async -> PhotosByDay {
        PhotosByDay(photos)
    }
}
