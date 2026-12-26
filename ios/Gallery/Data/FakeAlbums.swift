#if DEBUG
    import Foundation

    /// 가짜 사진으로 만든 앨범. `-fakeAlbums none` 이면 하나도 없다.
    /// `-fakeAlbums deletedElsewhere` 는 연 앨범이 곧 다른 곳에서 지워진다. 지우기를 묻는 창은 없다.
    struct FakeAlbums {
        private var made: [Made]
        private let device: [Made]
        private let deletesOpened: Bool

        private struct Made {
            let id: Album.ID
            var name: String
            var photos: Set<Photo.ID>
        }

        init(arguments: UserDefaults) {
            func every(_ step: Int, most: Int) -> Set<Photo.ID> {
                Set((0..<arguments.integer(forKey: "fakePhotos")).reversed().lazy.filter { $0 % step == 0 }.prefix(most).map { "\($0)" })
            }
            let kind = arguments.string(forKey: "fakeAlbums")
            deletesOpened = kind == "deletedElsewhere"
            made =
                kind == "none"
                ? []
                : [
                    Made(id: "summer", name: "여름 바다", photos: every(3, most: 60)),
                    Made(id: "family", name: "가족", photos: every(5, most: 2)),
                    Made(id: "empty", name: "아직 비어 있는 이름이 아주 긴 앨범이라 끝을 줄여야 하는 앨범", photos: []),
                ]
            device =
                kind == "none"
                ? []
                : [
                    Made(id: "screenshots", name: "스크린샷", photos: every(4, most: 40)),
                    Made(id: "selfies", name: "셀피", photos: every(9, most: 12)),
                ]
        }

        func albums(of photos: [Photo], covers: [Album.ID: Photo.ID]) -> [Album] {
            made.map { album($0, kind: .mine, photos: photos, cover: covers[$0.id]) }
                + device.map { album($0, kind: .device, photos: photos, cover: nil) }.filter { $0.count > 0 }
        }

        mutating func contents(of id: Album.ID, photos: [Photo], cover: Photo.ID?) -> AlbumContents? {
            if let mine = made.first(where: { $0.id == id }) {
                if deletesOpened { made.removeAll { $0.id == id } }
                return AlbumContents(
                    album: album(mine, kind: .mine, photos: photos, cover: cover), photos: photos.filter { mine.photos.contains($0.id) })
            }
            guard let album = device.first(where: { $0.id == id }) else { return nil }
            return AlbumContents(
                album: self.album(album, kind: .device, photos: photos, cover: nil), photos: photos.filter { album.photos.contains($0.id) })
        }

        private func album(_ made: Made, kind: Album.Kind, photos: [Photo], cover: Photo.ID?) -> Album {
            let mine = photos.filter { made.photos.contains($0.id) }
            let chosen = mine.first { $0.id == cover }
            let canChange = kind == .mine
            return Album(
                id: made.id, kind: kind, name: made.name, count: mine.count,
                strip: Array(([chosen].compactMap(\.self) + mine.filter { $0.id != chosen?.id }).prefix(Album.stripCount)),
                hasChosenCover: chosen != nil,
                abilities: AlbumAbilities(canRename: canChange, canDelete: canChange, canAdd: canChange, canRemove: canChange))
        }

        mutating func create(named name: String) -> Album.ID {
            let id = UUID().uuidString
            made.append(Made(id: id, name: name, photos: []))
            return id
        }

        mutating func delete(_ id: Album.ID) { made.removeAll { $0.id == id } }

        mutating func rename(_ id: Album.ID, to name: String) -> Bool {
            guard let place = made.firstIndex(where: { $0.id == id }) else { return false }
            made[place].name = name
            return true
        }

        mutating func add(_ photos: [Photo.ID], to id: Album.ID) -> Int? {
            guard let place = made.firstIndex(where: { $0.id == id }) else { return nil }
            let before = made[place].photos.count
            made[place].photos.formUnion(photos)
            return made[place].photos.count - before
        }

        mutating func remove(_ photos: [Photo.ID], from id: Album.ID) -> Bool {
            guard let place = made.firstIndex(where: { $0.id == id }) else { return false }
            made[place].photos.subtract(photos)
            return true
        }
    }

    extension FakePhotoLibrary {
        func albums(covers: [Album.ID: Photo.ID]) async -> [Album] { await fakeAlbums.albums(of: photos(), covers: covers) }

        func contents(of album: Album.ID, cover: Photo.ID?) async -> AlbumContents? {
            let photos = await photos()
            return fakeAlbums.contents(of: album, photos: photos, cover: cover)
        }

        func createAlbum(named name: String) async -> Album.ID? {
            defer { announce() }
            return fakeAlbums.create(named: name)
        }

        func rename(_ album: Album.ID, to name: String) async -> Bool {
            defer { announce() }
            return fakeAlbums.rename(album, to: name)
        }

        func deleteAlbum(_ album: Album.ID) async -> DeleteResult {
            guard !cancelsDeleting else { return .cancelled }
            defer { announce() }
            fakeAlbums.delete(album)
            return .deleted
        }

        func add(_ photos: [Photo.ID], to album: Album.ID) async -> Int? {
            defer { announce() }
            return fakeAlbums.add(photos, to: album)
        }

        func remove(_ photos: [Photo.ID], from album: Album.ID) async -> Bool {
            defer { announce() }
            return fakeAlbums.remove(photos, from: album)
        }
    }
#endif
