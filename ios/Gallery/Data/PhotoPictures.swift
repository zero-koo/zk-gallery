import UIKit

/// 전체 화면이 보이는 사진 한 장. 라이브러리의 사진이거나 다른 앱에서 연 사진이다.
nonisolated protocol ViewedPhoto: Identifiable, Equatable, Sendable where ID == String {
    /// 바뀌면 그림을 다시 읽는다.
    var modified: Date? { get }
    /// 바로 세운 너비와 높이. 픽셀이다. 아직 모르면 0 이다.
    var size: CGSize { get }
    /// 화면 낭독기가 읽는 글.
    var spokenName: LocalizedStringResource { get }
}

/// 전체 화면에 그림을 주는 곳.
@MainActor protocol PhotoPictures {
    /// 전체 화면의 그림. 흐린 것부터 온다.
    func image(of photo: String, _ wanted: LargeImage) -> AsyncStream<ImageStep>
    /// 메모리가 적은 곳인지. 그러면 크게 볼 곳을 새로 읽는 동안 앞서 읽은 것을 갖고 있지 않는다.
    var isShortOfMemory: Bool { get }
}

extension PhotoPictures {
    var isShortOfMemory: Bool { false }
}

/// 전체 화면이 청하는 그림.
nonisolated struct LargeImage: Equatable, Sendable {
    /// 이 안에 다 들어가는 픽셀 크기.
    let size: CGSize
    /// 사진에서 볼 곳. 너비와 높이가 1 이다. nil 이면 전체다.
    var part: CGRect?
    /// 원본이 iCloud 에만 있으면 받는다. 보고 있는 사진 한 장만 참이다.
    let mayDownload: Bool
}

nonisolated enum ImageStep: Sendable {
    case image(UIImage)
    /// iCloud 에서 받은 만큼. 0 부터 1 까지다.
    case receiving(Double)
    /// 원본을 iCloud 에서 받지 못했다.
    case notReceived
    /// 기기에 있는데 읽지 못했다.
    case broken
}
