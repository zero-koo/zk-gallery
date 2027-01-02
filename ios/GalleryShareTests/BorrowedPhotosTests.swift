import Testing
import UIKit
import UniformTypeIdentifiers

@Suite(.timeLimit(.minutes(1))) struct BorrowedPhotosTests {
    private let folder: Folder
    private let screen = LargeImage(size: CGSize(width: 100, height: 100), mayDownload: true)

    init() throws { folder = try Folder() }

    @Test func opensOnlyThePhotos() throws {
        let video = NSItemProvider()
        video.registerDataRepresentation(for: .mpeg4Movie) { _ in nil }
        let photos = BorrowedPhotos([try photo(), video, try photo(), NSItemProvider(object: "글" as NSString)])
        #expect(photos.pages.pages.count == 2)
        #expect(photos.left == 2)
    }

    @Test func knowsTheSizeOnceItIsRead() async throws {
        let photos = BorrowedPhotos([try photo(), try photo(width: 20)])
        #expect(photos.pages.pages.map(\.photo?.size) == [.zero, .zero])
        #expect(await steps(of: "1", in: photos) == ["receiving", "20.0"])
        #expect(photos.pages.pages.map(\.photo?.size) == [.zero, CGSize(width: 20, height: 40)])
    }

    @Test func saysWhenAPhotoCannotBeRead() async throws {
        let text = folder.url.appending(path: "text.jpg")
        try Data("not a picture".utf8).write(to: text)
        // 부른 앱이 사진을 내주지 못한 때.
        let silent = NSItemProvider()
        silent.registerDataRepresentation(for: .jpeg) { done in
            done(nil, CocoaError(.fileReadUnknown))
            return nil
        }
        let photos = BorrowedPhotos([try #require(NSItemProvider(contentsOf: text)), silent])
        #expect(await steps(of: "0", in: photos) == ["receiving", "broken"])
        #expect(await steps(of: "1", in: photos) == ["receiving", "broken"])
    }

    /// 받는 도중에 넘기거나 닫아도 마찬가지다.
    @Test func leavesNoFileBehind() async throws {
        let bytes = try Data(contentsOf: try Picture(type: .jpeg).write(to: folder.url))
        let given = NSItemProvider()
        given.registerDataRepresentation(for: .jpeg) { done in
            done(bytes, nil)
            return nil
        }
        let photos = BorrowedPhotos([given, try photo()])
        let before = files()
        for id in ["0", "1"] {
            #expect(await steps(of: id, in: photos) == ["receiving", "80.0"])
            for await _ in photos.image(of: id, screen) { break }
        }
        // 시스템은 함수가 끝난 뒤에 지운다. 처음에 있던 옆 테스트의 사본은 먼저 사라질 수 있어 새로 남은 것만 본다.
        while !files().isSubset(of: before) { try await Task.sleep(for: .milliseconds(10)) }
    }

    private func photo(width: Int = 80) throws -> NSItemProvider {
        try #require(NSItemProvider(contentsOf: try Picture(width: width, type: .jpeg).write(to: folder.url)))
    }

    private func steps(of photo: String, in photos: BorrowedPhotos) async -> [String] {
        var steps: [String] = []
        for await step in photos.image(of: photo, screen) {
            switch step {
            case .image(let image): steps.append("\(image.size.width)")
            case .receiving: steps.append("receiving")
            case .broken: steps.append("broken")
            case .notReceived: steps.append("notReceived")
            }
        }
        return steps
    }

    /// 이 프로세스가 파일을 둘 수 있는 곳의 파일. 다른 테스트의 폴더는 뺀다.
    /// 앱 안에서 돌아야 앱의 폴더만 온다. 앱 없이 돌면 시뮬레이터의 시스템이 함께 쓰는 폴더가 온다.
    private func files() -> Set<String> {
        let all = FileManager.default.enumerator(at: .temporaryDirectory, includingPropertiesForKeys: nil)?.allObjects as? [URL] ?? []
        return Set(all.map(\.path).filter { !$0.contains("/test-") })
    }
}
