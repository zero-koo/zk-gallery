@testable import Gallery

/// 앨범을 보지 않는 가짜 라이브러리의 답.
extension PhotoLibrary {
    func albums(covers _: [Album.ID: Photo.ID]) async -> [Album] { [] }
    func contents(of _: Album.ID, cover _: Photo.ID?) async -> AlbumContents? { nil }
    func createAlbum(named _: String) async -> Album.ID? { nil }
    func rename(_: Album.ID, to _: String) async -> Bool { false }
    func deleteAlbum(_: Album.ID) async -> DeleteResult { .failed }
    func add(_: [Photo.ID], to _: Album.ID) async -> Int? { nil }
    func remove(_: [Photo.ID], from _: Album.ID) async -> Bool { false }
}
