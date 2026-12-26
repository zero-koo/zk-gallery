import XCTest

@MainActor final class SelectionTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testSelectsByDraggingAndThenByTapping() {
        launch()
        let photos = app.photos
        let (first, last) = (photos.element(boundBy: 4), photos.element(boundBy: 12))
        first.press(forDuration: 0.8, thenDragTo: last, withVelocity: .slow, thenHoldForDuration: 0.3)
        XCTAssertTrue(app.navigationBars["9장 고름"].appears())
        XCTAssertEqual(app.photos.matching(NSPredicate(format: "selected == YES")).count, 9)

        // 고르는 동안 누르면 열지 않고 빼거나 넣는다.
        last.tap()
        XCTAssertTrue(app.navigationBars["8장 고름"].appears())
        photos.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["9장 고름"].appears())
        app.buttons["고르기 끝내기"].tap()
        XCTAssertTrue(app.buttons["고르기"].appears())
        XCTAssertTrue(app.buttons["달력"].appears())
    }

    /// 가운데에서는 넘어가지 않는다.
    func testDraggingInTheMiddleDoesNotScroll() {
        launch()
        let before = app.photos.firstMatch.frame.minY
        let middle = app.windows.firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.72))
        app.photos.element(boundBy: 4).coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
            .press(forDuration: 0.8, thenDragTo: middle, withVelocity: .default, thenHoldForDuration: 1)
        XCTAssertTrue(eventually { chosenCount > 10 })
        XCTAssertEqual(app.photos.firstMatch.frame.minY, before)
    }

    func testDraggingToTheEndScrollsAndKeepsSelecting() {
        launch(photos: 2000)
        let window = app.windows.firstMatch
        let bottom = window.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.9))
        app.photos.element(boundBy: 0).coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).press(
            forDuration: 0.8, thenDragTo: bottom, withVelocity: .default, thenHoldForDuration: 2)
        XCTAssertTrue(eventually { chosenCount > 60 })
    }

    func testCancellingDeletingKeepsTheSelection() {
        launch(["-fakeCancelsDeleting", "YES", "-fakeStaysShown", "YES"])
        select(2)
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.staticTexts["사진을 지우지 않았어요"].appears())
        XCTAssertTrue(app.navigationBars["2장 고름"].exists)
    }

    func testDeletingEndsSelecting() {
        launch(photos: 5)
        select(2)
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.buttons["고르기"].appears())
        XCTAssertTrue(eventually { app.photos.count == 3 })
    }

    func testFavoriteFillsWhenAllAreFavorites() {
        launch(photos: 5)
        select(2)
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(eventually { app.switches["즐겨찾기"].value as? String == "1" })
        XCTAssertTrue(app.photos.element(boundBy: 1).label.hasSuffix(", 즐겨찾기"))
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(eventually { app.switches["즐겨찾기"].value as? String == "0" })
        XCTAssertTrue(app.navigationBars["2장 고름"].exists)
    }

    func testReceivingForSharingCanBeCancelled() {
        launch(["-fakeOriginals", "receiving"])
        select(2)
        app.buttons["공유"].tap()
        let receiving = app.descendants(matching: .any)["iCloud 에서 원본을 받는 중"].firstMatch
        XCTAssertTrue(receiving.appears())
        XCTAssertEqual(receiving.value as? String, "20%")
        XCTAssertFalse(app.buttons["공유"].isEnabled)
        app.buttons["취소"].tap()
        XCTAssertTrue(receiving.disappears())
        XCTAssertTrue(app.navigationBars["2장 고름"].exists)
        XCTAssertTrue(app.buttons["공유"].isEnabled)
    }

    func testTellsHowManyWereNotReceivedBeforeSharingTheRest() {
        launch(["-fakeOriginals", "notReceived"])
        select(3)
        app.buttons["공유"].tap()
        XCTAssertTrue(app.alerts["1장은 원본을 받지 못했어요"].appears())
        app.alerts.buttons["나머지 2장 공유"].tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].appears())
    }

    private var chosenCount: Int {
        Int(app.navigationBars.firstMatch.identifier.replacing("장 고름", with: "")) ?? 0
    }

    private func select(_ count: Int) {
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        for photo in 0..<count {
            app.photos.element(boundBy: photo).tap()
            XCTAssertTrue(app.navigationBars["\(photo + 1)장 고름"].appears())
        }
    }

    private func launch(_ arguments: [String] = [], photos: Int = 300) {
        app.launchArguments =
            ["-fakePhotoAccess", "full", "-fakePhotos", "\(photos)", "-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR"] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}
