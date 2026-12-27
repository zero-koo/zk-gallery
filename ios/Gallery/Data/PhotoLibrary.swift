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
protocol PhotoLibrary: PhotoPictures {
    var access: PhotoAccess { get }
    /// 사진이나 고른 사진이 바뀔 때마다 알린다. 사진을 볼 수 있을 때만 듣는다.
    var changes: AsyncStream<Void> { get }

    /// 시스템의 창으로 권한을 묻고 답을 기다린다.
    func requestAccess() async
    /// 일부 허용에서 볼 사진을 고르는 시스템의 화면을 연다.
    func pickPhotos()

    /// 볼 수 있는 모든 사진. 순서는 정해져 있지 않다.
    func photos() async -> [Photo]
    /// 찍은 곳이 적힌 사진의 자리. 파일은 열지 않는다.
    func places() async -> [Photo.ID: Place]
    /// 한 변이 [side] 픽셀인 칸을 채우는 그림. 흐린 것부터 온다. iCloud 에서 받지 않으므로 흐린 것만 오거나 아무것도 오지 않을 수 있다.
    func thumbnails(of photo: Photo.ID, side: Int) -> AsyncStream<UIImage>

    /// 공유할 원본을 임시 폴더에 꺼낸다. 다 쓰면 [FileStep.file] 의 폴더를 지운다.
    func original(of photo: Photo.ID) -> AsyncStream<FileStep>
    /// 없는 사진이면 nil 이다.
    func details(of photo: Photo.ID) async -> PhotoDetails?
    /// 없는 사진은 답에 없다.
    func abilities(for photos: [Photo.ID]) async -> [Photo.ID: PhotoAbilities]
    /// 바꿀 수 없는 사진이 섞여 있으면 아무것도 바꾸지 않고 거짓이다.
    func setFavorite(_ isFavorite: Bool, of photos: [Photo.ID]) async -> Bool
    /// 몇 장이든 iOS 가 먼저 확인을 한 번 묻는다. 답이 오지 않을 수 있으므로 사진이 목록에서 없어지는 것도 함께 본다.
    /// 지울 수 없는 사진이 섞여 있으면 묻지 않고 실패한다.
    func delete(_ photos: [Photo.ID]) async -> DeleteResult

    // MARK: 앨범

    /// 내 앨범은 사진 앱에 놓인 순서대로, 기기 앨범은 사진이 많은 것부터 놓는다. [covers] 는 고른 표지다.
    func albums(covers: [Album.ID: Photo.ID]) async -> [Album]
    /// 없는 앨범이면 nil 이다. 사진의 순서는 정해져 있지 않다.
    func contents(of album: Album.ID, cover: Photo.ID?) async -> AlbumContents?
    /// 실패하면 nil 이다.
    func createAlbum(named name: String) async -> Album.ID?
    func rename(_ album: Album.ID, to name: String) async -> Bool
    /// 앨범만 지우고 사진은 남긴다. iOS 가 먼저 확인을 묻는다.
    func deleteAlbum(_ album: Album.ID) async -> DeleteResult
    /// 새로 들어간 장수. 실패하면 nil 이다.
    func add(_ photos: [Photo.ID], to album: Album.ID) async -> Int?
    func remove(_ photos: [Photo.ID], from album: Album.ID) async -> Bool
}

nonisolated enum FileStep: Equatable, Sendable {
    case receiving(Double)
    case file(URL)
    case failed
}

nonisolated struct PhotoDetails: Equatable, Sendable {
    let taken: Date
    let name: String?
    let size: CGSize
    /// 원본이 기기에 있을 때만 안다.
    let bytes: Int64?
    let albums: [String]
}

/// 컴퓨터에서 옮겨 온 사진이나 공유 앨범의 사진은 고칠 수 없다.
nonisolated struct PhotoAbilities: Equatable, Sendable {
    var canFavorite = false
    var canDelete = false
    /// 공유 앨범의 사진은 그 앨범에만 보여, 태그를 달아도 태그의 격자에 나오지 않는다.
    var canTag = false
}

nonisolated enum DeleteResult: Sendable {
    case deleted, cancelled, failed
}
