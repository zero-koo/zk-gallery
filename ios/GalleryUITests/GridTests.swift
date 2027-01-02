import XCTest

@MainActor final class GridTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    override func tearDown() async throws {
        XCUIDevice.shared.orientation = .portrait
    }

    func testEveryPhotoSaysItsDate() {
        launch(photos: 100, language: "en")
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: .now)!
        let date = yesterday.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "en_US")))
        XCTAssertTrue(app.buttons["Photo, \(date)"].firstMatch.exists)
        XCTAssertTrue(app.buttons["Photo, \(date), favorite"].exists)
    }

    func testFastScrollerReachesTheOldestPhoto() throws {
        app.launchArguments = ["-fakeStaysShown", "YES"]
        launch(photos: 2000)
        // 만든 사진은 어제부터 있다.
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: .now)!
        let month = yesterday.formatted(Date.FormatStyle(locale: Locale(identifier: "ko_KR")).month(.wide))
        let title = app.navigationBars.firstMatch
        XCTAssertTrue(eventually { title.identifier.hasSuffix(month) })
        let newest = title.identifier
        app.swipeUp(velocity: .slow)
        let window = app.windows.firstMatch.frame
        let handle = app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: window.width - 24, dy: 160))
        handle.press(forDuration: 0.1, thenDragTo: handle.withOffset(CGVector(dx: 0, dy: window.height)))

        XCTAssertNotEqual(app.navigationBars.firstMatch.identifier, newest)
        let menu = app.buttons["사진"].frame.minY
        let end = try app.lowestPhoto()
        XCTAssertLessThanOrEqual(end, menu)
        XCTAssertGreaterThan(end, menu - 40)
    }

    func testPinchingChangesTheColumnsAndKeepsThem() {
        launch(photos: 300)
        func side() -> CGFloat { app.photos.firstMatch.frame.width }
        app.pinch(withScale: 3, velocity: 3)
        let half = (app.frame.width - 64) / 2
        XCTAssertTrue(eventually { abs(side() - half) < 2 })

        app.terminate()
        app.launchArguments += ["-keepsSettings", "YES"]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
        XCTAssertEqual(side(), half, accuracy: 2)

        // 앱 전체에서 오므리면 손가락이 상태 막대와 메뉴 위에서 시작한다.
        app.photos.element(boundBy: 2).pinch(withScale: 0.5, velocity: -1)
        XCTAssertTrue(eventually { side() < half * 0.7 })
    }

    func testNewPhotosDoNotMoveTheOnesBeingSeen() throws {
        launch(photos: 300, access: "partial")
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let seen = app.photos.element(boundBy: 12)
        let (name, frame) = (seen.label, seen.frame)
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].appears())
        let now = try XCTUnwrap(app.photoFrames()[name])
        XCTAssertTrue(now.contains { abs($0.minY - frame.minY) < 1 })
    }

    func testNewPhotosAppearWhenSeeingTheTop() {
        launch(photos: 300, access: "partial")
        // 맨 위에서 열 수를 바꾼 뒤에도 맨 위를 보는 것이다.
        let before = app.photos.firstMatch.frame.width
        app.photos.element(boundBy: 0).pinch(withScale: 0.5, velocity: -1)
        // 바뀌는 도중의 자리를 재지 않게 두 번 이어서 같을 때까지 본다.
        var first = CGRect.zero
        XCTAssertTrue(
            eventually {
                let last = first
                first = app.photos.firstMatch.frame
                return first == last && first.width < before * 0.8
            })
        let top = first.minY
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].appears())
        let today = Date.now.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "ko_KR")))
        let newest = app.photos.matching(NSPredicate(format: "label BEGINSWITH %@", today)).firstMatch
        XCTAssertTrue(newest.appears())
        XCTAssertEqual(newest.frame.minY, top, accuracy: 1)
    }

    func testTurningTheScreenBackShowsTheSamePlace() throws {
        launch(photos: 1000)
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let before = try seenPhotos()
        for _ in 0..<2 {
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
            XCUIDevice.shared.orientation = .portrait
            XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        }
        XCTAssertTrue(eventually { shows(before) })
    }

    func testTurningTheScreenWithAFingerDownKeepsThePlace() throws {
        launch(photos: 1000)
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let first = try seenPhotos()
        var held = first
        let title = app.navigationBars.firstMatch.frame.maxY
        try app.touch(app.fingerKeptDown) { [self] in
            XCTAssertTrue(
                eventually {
                    let last = held
                    held = (try? seenPhotos()) ?? held
                    return held != first && held == last
                })
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        }
        let below = held.compactMap { date, frames in frames.map(\.minY).filter { $0 >= title }.min().map { (date, $0) } }
        let top = try XCTUnwrap(below.min { $0.1 < $1.1 }).0
        XCTAssertTrue(eventually { (try? seenPhotos())?[top] != nil })
        XCUIDevice.shared.orientation = .portrait
        XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        XCTAssertTrue(eventually { shows(held) })
    }

    func testDraggingTheCornerOfTheWindowKeepsThePlace() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        launch(photos: 1000)
        try app.fillTheScreen()
        let screen = app.window.frame
        let small = CGPoint(x: screen.maxX - 400, y: screen.maxY - 330)
        let large = CGPoint(x: screen.maxX - 10, y: screen.maxY - 90)
        try app.dragCorner(through: [large])
        app.swipeUp(velocity: .slow)
        let before = try seenPhotos()
        try app.dragCorner(through: [small, large, small, large])
        XCTAssertTrue(eventually { shows(before) })
        try app.fillTheScreen()
    }

    func testTappingTheStatusBarShowsTheTop() throws {
        launch(photos: 1000)
        let top = try seenPhotos()
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        XCTAssertFalse(shows(top))
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: 60, dy: 15)).tap()
        XCTAssertTrue(eventually { shows(top) })
    }

    /// 화면에 다 보이는 사진. 화면 밖에 미리 놓인 칸은 1pt 가 안 되게 어긋나도 달라질 수 있다.
    private func seenPhotos() throws -> [String: [CGRect]] {
        let screen = app.window.frame
        let seen = try app.photoFrames().mapValues { $0.filter(screen.contains) }.filter { !$0.value.isEmpty }
        XCTAssertFalse(seen.isEmpty)
        return seen
    }

    private func shows(_ photos: [String: [CGRect]]) -> Bool {
        guard let now = try? app.photoFrames() else { return false }
        return photos.allSatisfy { date, frames in
            frames.allSatisfy { frame in
                now[date, default: []].contains { abs($0.minY - frame.minY) < 1 && $0.minX == frame.minX }
            }
        }
    }

    private func launch(photos: Int, language: String = "ko", access: String = "full") {
        app.launchArguments += [
            "-AppleLanguages", "(\(language))", "-AppleLocale", language == "ko" ? "ko_KR" : "en_US",
            "-fakePhotoAccess", access, "-fakePhotos", "\(photos)",
        ]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}

extension XCUIApplication {
    /// 격자의 사진. 다른 단추도 있어 읽는 글로 가린다.
    var photos: XCUIElementQuery { buttons.matching(Self.isPhoto) }

    private static var isPhoto: NSPredicate {
        NSPredicate(format: "label CONTAINS '일 사진' OR label BEGINSWITH 'Photo, ' OR label BEGINSWITH 'Foto, '")
    }

    /// 놓인 사진의 자리. 화면을 한 번에 읽는다. 사진마다 물으면 느린 기기에서 화면 하나에 십여 초가 걸린다.
    func photoFrames() throws -> [String: [CGRect]] {
        func images(_ element: any XCUIElementSnapshot) -> [any XCUIElementSnapshot] {
            (element.elementType == .button ? [element] : []) + element.children.flatMap(images)
        }
        let photos = try images(snapshot()).filter { Self.isPhoto.evaluate(with: ["label": $0.label]) }
        return Dictionary(grouping: photos, by: \.label).mapValues { $0.map(\.frame) }
    }

    func lowestPhoto() throws -> CGFloat {
        try photoFrames().values.joined().map(\.maxY).max() ?? 0
    }
}
