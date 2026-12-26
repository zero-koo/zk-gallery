import ImageIO
import XCTest

/// 앱의 공유 메뉴에서 이 앱을 골라, 확장이 받은 사진을 보이고 남기지 않는지 본다.
/// 확장은 앱에 준 언어가 아니라 기기의 언어를 따르므로 두 언어의 이름으로 찾는다.
@MainActor final class ShareExtensionTests: XCTestCase {
    private let app = XCUIApplication()
    /// 공유하기 전부터 기기의 임시 폴더에 있던 것. 권한 창의 아이콘이 그렇다.
    private var systemPictures: Set<URL> = []

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testSharedPhotosOpenAndLeaveNothingBehind() throws {
        try share(3)
        XCTAssertTrue(reads("1 / 3"))
        try leaveACopy()

        turnThePage()
        XCTAssertTrue(reads("2 / 3"))
        photo.doubleTap()
        photo.pinch(withScale: 2, velocity: 2)
        // 커진 채로 읽는 도중에 닫는다.
        close.tap()
        try leavesNothing()
    }

    func testDraggingDownClosesAndLeavesNothingBehind() throws {
        try share(2)
        try leaveACopy()
        turnThePage()
        XCTAssertTrue(reads("2 / 2"))
        let top = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.12))
        top.press(forDuration: 0.1, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.95)))
        XCTAssertTrue(photo.disappears())
        // 공유 판은 남는다. 앱이 꺼낸 파일은 그것까지 닫혀야 지운다.
        XCTAssertTrue(eventually { app.cells["zk-gallery"].firstMatch.isHittable })
        // 시스템의 공유 판에는 닫기 단추가 없어 바깥을 누른다.
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.14)).tap()
        try leavesNothing()
    }

    func testPassesTheAccessibilityAudit() throws {
        try share(2)
        try app.audit()
    }

    func testTappingHidesTheButtons() throws {
        try share(1)
        photo.tap()
        XCTAssertTrue(close.disappears())
        photo.tap()
        XCTAssertTrue(close.appears())
    }

    // MARK: 확장의 화면

    private var close: XCUIElement { either("닫기", "Close", in: app.buttons) }
    private var photo: XCUIElement { either("다른 앱에서 연 사진", "Photo opened from another app", in: app.images) }

    private func either(_ korean: String, _ english: String, in elements: XCUIElementQuery) -> XCUIElement {
        elements.matching(NSPredicate(format: "label IN %@", [korean, english])).firstMatch
    }

    /// 확장이 첫 손짓을 0.2초 늦게 받을 때가 있다. 그동안 끝나는 쓸기는 움직임이 하나로 뭉쳐 넘어가지 않는다.
    /// XCUITest 는 확장이 한가해지기를 기다리지 않으므로, 손을 댄 채 기다렸다가 반 장 넘게 끈다.
    private func turnThePage() {
        let right = photo.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5))
        right.press(forDuration: 0.5, thenDragTo: photo.coordinate(withNormalizedOffset: CGVector(dx: 0.1, dy: 0.5)))
    }

    private func reads(_ count: String) -> Bool {
        let numbers = count.components(separatedBy: " / ")
        return eventually {
            app.descendants(matching: .any).matching(NSPredicate(format: "label IN %@", ["사진", "Photos"])).allElementsBoundByIndex.contains
            {
                let value = $0.value as? String ?? ""
                return numbers.allSatisfy(value.contains)
            }
        }
    }

    private func share(_ count: Int) throws {
        app.launchArguments = ["-fakePhotoAccess", "full", "-fakePhotos", "60", "-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR"]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
        systemPictures = Set(pictures(in: try device().appending(path: "tmp")))
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        for photo in 0..<count {
            app.photos.element(boundBy: photo).tap()
            XCTAssertTrue(app.navigationBars["\(photo + 1)장 고름"].appears())
        }
        app.buttons["공유"].tap()
        let gallery = app.cells["zk-gallery"].firstMatch
        XCTAssertTrue(gallery.appears())
        XCTAssertTrue(eventually { gallery.isHittable })
        gallery.tap()
        XCTAssertTrue(close.appears())
        XCTAssertTrue(photo.appears())
    }

    // MARK: 남은 파일

    /// 읽는 도중에 그만두면 시스템이 만든 사본이 남기도 한다. 그것을 흉내 낸다.
    private func leaveACopy() throws {
        let taken = try XCTUnwrap(try copies().first, "공유하는 동안에는 앱이 꺼낸 파일이 있다")
        let left = try folder(of: "com.zerokoo.gallery.share").appending(path: "tmp/TemporaryItems/\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: left, withIntermediateDirectories: true)
        try FileManager.default.copyItem(at: taken, to: left.appending(path: "left.png"))
        XCTAssertTrue(try copies().contains { $0.lastPathComponent == "left.png" })
    }

    private func leavesNothing() throws {
        XCTAssertTrue(photo.disappears())
        XCTAssertTrue(app.otherElements["ActivityListView"].disappears())
        var left: [String] = []
        XCTAssertTrue(
            eventually {
                left = (try? copies().map(\.path)) ?? ["읽지 못함"]
                return left.isEmpty
            }, left.joined(separator: "\n"))
    }

    /// 앱과 확장의 폴더에 있는 그림 파일과, 공유한 뒤 기기의 임시 폴더에 생긴 것.
    private func copies() throws -> [URL] {
        try pictures(in: folder(of: "com.zerokoo.gallery")) + pictures(in: folder(of: "com.zerokoo.gallery.share"))
            + pictures(in: device().appending(path: "tmp")).filter { !systemPictures.contains($0) }
    }

    private func pictures(in folder: URL) -> [URL] {
        (FileManager.default.enumerator(at: folder, includingPropertiesForKeys: nil)?.allObjects as? [URL] ?? []).filter(isPicture)
    }

    /// 시뮬레이터에서는 다른 앱의 폴더도 읽을 수 있다. 확장의 폴더는 처음 연 뒤에 생긴다.
    private func folder(of owner: String) throws -> URL {
        let all = try ["Application", "PluginKitPlugin"].flatMap {
            try FileManager.default.contentsOfDirectory(
                at: device().appending(path: "Containers/Data/\($0)"), includingPropertiesForKeys: nil)
        }
        return try XCTUnwrap(
            all.first {
                let facts = NSDictionary(contentsOf: $0.appending(path: ".com.apple.mobile_container_manager.metadata.plist"))
                return facts?["MCMMetadataIdentifier"] as? String == owner
            }, owner)
    }

    private func device() throws -> URL {
        URL(filePath: try XCTUnwrap(ProcessInfo.processInfo.environment["SIMULATOR_SHARED_RESOURCES_DIRECTORY"]))
    }

    /// 이름이 아니라 내용으로 본다. 시스템이 앱을 바꿀 때 보이려고 찍어 두는 화면(ktx)은 받은 파일이 아니다.
    private func isPicture(_ file: URL) -> Bool {
        guard !file.hasDirectoryPath, file.pathExtension != "ktx", let source = CGImageSourceCreateWithURL(file as CFURL, nil) else {
            return false
        }
        return CGImageSourceGetCount(source) > 0
    }
}
