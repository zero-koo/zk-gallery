import XCTest

@MainActor final class GridTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testEveryPhotoSaysItsDate() {
        launch(photos: 100, language: "en")
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: .now)!
        let date = yesterday.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "en_US")))
        XCTAssertTrue(app.buttons["Photo, \(date)"].firstMatch.exists)
        XCTAssertTrue(app.buttons["Photo, \(date), favorite"].exists)
    }

    func testFastScrollerReachesTheOldestPhoto() throws {
        launch(photos: 2000)
        let newest = app.navigationBars.firstMatch.identifier
        app.swipeUp()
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
        XCTAssertTrue(wait { abs(side() - half) < 2 })

        app.terminate()
        app.launchArguments += ["-keepsSettings", "YES"]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.waitForExistence(timeout: 30))
        XCTAssertEqual(side(), half, accuracy: 2)

        // 앱 전체에서 오므리면 손가락이 상태 막대와 메뉴 위에서 시작한다.
        app.photos.element(boundBy: 2).pinch(withScale: 0.5, velocity: -1)
        XCTAssertTrue(wait { side() < half * 0.7 })
    }

    func testNewPhotosDoNotMoveTheOnesBeingSeen() throws {
        launch(photos: 300, access: "partial")
        app.swipeUp()
        app.swipeUp()
        let seen = app.photos.element(boundBy: 12)
        let (name, frame) = (seen.label, seen.frame)
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].waitForExistence(timeout: 10))
        let now = try XCTUnwrap(app.photoFrames()[name])
        XCTAssertTrue(now.contains { abs($0.minY - frame.minY) < 1 })
    }

    func testNewPhotosAppearWhenSeeingTheTop() {
        launch(photos: 300, access: "partial")
        // 맨 위에서 열 수를 바꾼 뒤에도 맨 위를 보는 것이다.
        let before = app.photos.firstMatch.frame.width
        app.photos.element(boundBy: 0).pinch(withScale: 0.5, velocity: -1)
        XCTAssertTrue(wait { self.app.photos.firstMatch.frame.width < before * 0.8 })
        let top = app.photos.firstMatch.frame.minY
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].waitForExistence(timeout: 10))
        let today = Date.now.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "ko_KR")))
        let newest = app.photos.matching(NSPredicate(format: "label BEGINSWITH %@", today)).firstMatch
        XCTAssertTrue(newest.waitForExistence(timeout: 5))
        XCTAssertEqual(newest.frame.minY, top, accuracy: 1)
    }

    func testTurningTheScreenBackShowsTheSamePlace() throws {
        launch(photos: 1000)
        app.swipeUp()
        app.swipeUp()
        let before = try app.photoFrames()
        for _ in 0..<2 {
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(wait { self.app.frame.width > self.app.frame.height })
            XCUIDevice.shared.orientation = .portrait
            XCTAssertTrue(wait { self.app.frame.width < self.app.frame.height })
        }
        XCTAssertTrue(
            wait {
                guard let after = try? self.app.photoFrames(), after.keys == before.keys else { return false }
                return before.allSatisfy { date, frames in
                    let now = after[date]!
                    return now.count == frames.count && zip(now, frames).allSatisfy { abs($0.minY - $1.minY) < 1 && $0.minX == $1.minX }
                }
            }
        )
    }

    private func launch(photos: Int, language: String = "ko", access: String = "full") {
        app.launchArguments = [
            "-AppleLanguages", "(\(language))", "-AppleLocale", language == "ko" ? "ko_KR" : "en_US",
            "-fakePhotoAccess", access, "-fakePhotos", "\(photos)",
        ]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.waitForExistence(timeout: 30))
    }

    private func wait(_ condition: @escaping () -> Bool) -> Bool {
        let expectation = XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in condition() }, object: nil)
        return XCTWaiter.wait(for: [expectation], timeout: 15) == .completed
    }
}

extension XCUIApplication {
    /// 격자의 사진. 다른 단추도 있어 읽는 글로 가린다.
    var photos: XCUIElementQuery {
        buttons.matching(NSPredicate(format: "label CONTAINS '일 사진' OR label BEGINSWITH 'Photo, '"))
    }

    /// 놓인 사진의 자리. 화면을 한 번에 읽는다. 사진마다 물으면 느린 기기에서 화면 하나에 십여 초가 걸린다.
    func photoFrames() throws -> [String: [CGRect]] {
        func images(_ element: any XCUIElementSnapshot) -> [any XCUIElementSnapshot] {
            (element.elementType == .button ? [element] : []) + element.children.flatMap(images)
        }
        let photos = try images(snapshot()).filter { $0.label.contains("일 사진") || $0.label.hasPrefix("Photo, ") }
        return Dictionary(grouping: photos, by: \.label).mapValues { $0.map(\.frame) }
    }

    func lowestPhoto() throws -> CGFloat {
        try photoFrames().values.joined().map(\.maxY).max() ?? 0
    }
}
