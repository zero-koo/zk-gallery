import Testing
import UIKit
import UniformTypeIdentifiers

struct PictureFileTests {
    private let folder: Folder

    init() throws { folder = try Folder() }

    /// 파일에 RGBW 로 놓인 그림을 방향대로 세우면 보일 모양.
    @Test(arguments: zip(1...8, ["RGBW", "GRWB", "WBGR", "BWRG", "RBGW", "BRWG", "WGBR", "GWRB"]))
    func standsUpright(orientation: Int, corners: String) throws {
        let file = try #require(PictureFile(try Picture(type: .jpeg, orientation: orientation).write(to: folder.url)))
        #expect(file.size == (orientation < 5 ? CGSize(width: 80, height: 40) : CGSize(width: 40, height: 80)))
        let room = CGSize(width: 1000, height: 1000)
        let whole = try #require(file.image(part: nil, in: room))
        #expect(whole.size == file.size)
        #expect(whole.corners == corners)

        let bottomRight = try #require(file.image(part: CGRect(x: 0.5, y: 0.5, width: 0.5, height: 0.5), in: room))
        #expect(bottomRight.size == CGSize(width: file.size.width / 2, height: file.size.height / 2))
        #expect(bottomRight.corners == String(repeating: corners.last!, count: 4))
    }

    @Test(arguments: [UTType.jpeg, .heic, .png, .tiff, .gif])
    func shrinksToTheRoom(type: UTType) throws {
        let file = try #require(PictureFile(try Picture(width: 2000, height: 1000, type: type).write(to: folder.url)))
        let image = try #require(file.image(part: nil, in: CGSize(width: 100, height: 200)))
        #expect(image.size == CGSize(width: 100, height: 50))
        #expect(image.corners == "RGBW")
    }

    /// 한꺼번에 풀면 확장이 꺼질 만큼 큰 그림이다. 나눠 담은 PNG 는 줄여 읽지도 못한다.
    @Test func doesNotOpenWhatWouldTakeTooMuchMemory() throws {
        let room = CGSize(width: 1000, height: 1000)
        let part = CGRect(x: 0, y: 0, width: 0.1, height: 0.1)
        let big = try #require(PictureFile(try Picture(width: 5000, height: 4000).write(to: folder.url)))
        // 원본을 다 풀 수 없으면 반으로 줄여 읽는다. 자리는 그대로다.
        #expect(big.image(part: part, in: room)?.corners == "RRRR")
        let woven = try #require(PictureFile(try Picture(width: 5000, height: 4000, isInterlaced: true).write(to: folder.url)))
        #expect(woven.image(part: nil, in: room) == nil)
    }

    @Test func aFileThatIsNotAPictureIsNotOpened() throws {
        let file = folder.url.appending(path: "text.jpg")
        try Data("not a picture".utf8).write(to: file)
        #expect(PictureFile(file) == nil)
    }
}
