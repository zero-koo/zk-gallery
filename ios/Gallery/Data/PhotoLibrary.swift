import UIKit

/// 이 앱이 볼 수 있는 사진의 범위. 상태마다 보이는 화면은 docs/specs/ios-v1.md 의 권한 표에 있다.
enum PhotoAccess: Equatable {
    case notAsked, denied, full
    /// 스크린 타임이나 기기를 관리하는 곳이 막았다. 사용자가 바꿀 수 없다.
    case restricted
    /// 사용자가 고른 사진만 보인다.
    case partial
}

/// 화면이 보는 사진 라이브러리. 화면은 PhotoKit 을 바로 부르지 않는다.
protocol PhotoLibrary {
    var access: PhotoAccess { get }
    /// 사진이나 고른 사진이 바뀔 때마다 알린다. 사진을 볼 수 있을 때만 듣는다.
    var changes: AsyncStream<Void> { get }

    /// 시스템의 창으로 권한을 묻고 답을 기다린다.
    func requestAccess() async
    /// 일부 허용에서 볼 사진을 고르는 시스템의 화면을 연다.
    func pickPhotos()

    /// 볼 수 있는 모든 사진. 순서는 정해져 있지 않다.
    func photos() async -> [Photo]
    /// 한 변이 [side] 픽셀인 칸을 채우는 그림. 흐린 것부터 온다. iCloud 에서 받지 않으므로 흐린 것만 오거나 아무것도 오지 않을 수 있다.
    func thumbnails(of photo: Photo.ID, side: Int) -> AsyncStream<UIImage>
}
