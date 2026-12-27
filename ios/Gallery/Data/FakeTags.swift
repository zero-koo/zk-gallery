#if DEBUG
    import Foundation

    /// UI 테스트가 켤 때 담아 두는 태그. `-fakeTags some` 은 `-fakePhotos 300` 의 최근 사진에 단다. `-fakeTags unreadable` 은 읽을 수 없는 파일을 둔다.
    enum FakeTags {
        static func seed(from arguments: UserDefaults) {
            switch arguments.string(forKey: "fakeTags") {
            case "some": try? AppFolder.save(some, to: TagStore.file, in: AppFolder.url)
            case "unreadable": AppFolder.write("not tags", to: TagStore.file, in: AppFolder.url)
            default: break
            }
        }

        private static var some: TagBook {
            var book = TagBook()
            for (name, photos) in [
                ("가족/제주/2026", 290...292), ("가족/제주", 293...294), ("가족/부산", 280...286), ("반려동물", 270...271), ("여행/교토", 260...268),
                ("음식", 294...297),
            ] {
                if case .usable(let path) = TagPath.read(name) { _ = book.add(path, to: Set(photos.map(String.init))) }
            }
            return book
        }
    }
#endif
