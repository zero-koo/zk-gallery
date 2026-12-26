import Foundation

/// 사용자가 고른 앨범의 표지. 사진 앱의 표지는 바꿀 수 없어 이 앱에만 담는다.
/// 고른 사진이 보이지 않아도 지우지 않는다. 일부 허용이거나 지운 사진을 되돌리면 다시 쓴다.
struct AlbumCovers {
    private(set) var chosen: [Album.ID: Photo.ID]
    private let folder: URL
    private static let file = "covers.json"

    init(folder: URL = AppFolder.url) {
        self.folder = folder
        chosen = AppFolder.read([Album.ID: Photo.ID].self, from: Self.file, in: folder) ?? [:]
    }

    mutating func choose(_ photo: Photo.ID?, for album: Album.ID) {
        chosen[album] = photo
        AppFolder.write(chosen, to: Self.file, in: folder)
    }
}
