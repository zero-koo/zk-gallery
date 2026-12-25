import XCTest

@MainActor final class MenuTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testOpensOnPhotosInKorean() {
        launch(language: "ko")
        assertMenu(["사진", "달력", "지도", "앨범", "더보기"])
    }

    func testOpensOnPhotosInEnglish() {
        launch(language: "en")
        assertMenu(["Photos", "Calendar", "Map", "Albums", "More"])
    }

    func testMoreScreenGoesBackToTheTabItWasOpenedFrom() {
        launch(language: "ko")
        menuButton("달력").tap()

        openMore("설정")
        XCTAssertTrue(app.navigationBars["설정"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["더보기"].isSelected)
        XCTAssertFalse(menuButton("달력").isSelected)

        openMore("앱 정보")
        XCTAssertTrue(app.navigationBars["앱 정보"].waitForExistence(timeout: 10))

        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.navigationBars["달력"].waitForExistence(timeout: 10))
        XCTAssertTrue(menuButton("달력").isSelected)
    }

    func testPickingATabClosesTheMoreScreen() {
        launch(language: "ko")
        app.buttons["지도"].tap()
        openMore("휴지통")
        XCTAssertTrue(app.navigationBars["휴지통"].buttons["BackButton"].waitForExistence(timeout: 10))

        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].waitForExistence(timeout: 10))

        app.buttons["사진"].tap()
        XCTAssertTrue(app.navigationBars["사진"].waitForExistence(timeout: 10))
    }

    func testTheLastRowStopsAboveTheMenuAndStaysThereAfterAnotherTab() throws {
        launch(language: "ko", arguments: ["-fakePhotos", "100"])
        XCTAssertTrue(app.photos.firstMatch.waitForExistence(timeout: 30))
        for _ in 0..<6 { app.swipeUp(velocity: .fast) }

        let end = try app.lowestPhoto()
        XCTAssertLessThanOrEqual(end, menuButton("사진").frame.minY)
        XCTAssertGreaterThan(end, menuButton("사진").frame.minY - 40)

        app.buttons["달력"].tap()
        XCTAssertTrue(app.navigationBars["달력"].waitForExistence(timeout: 10))
        app.buttons["사진"].tap()
        XCTAssertTrue(app.photos.firstMatch.waitForExistence(timeout: 10))
        XCTAssertEqual(try app.lowestPhoto(), end, accuracy: 1)
    }

    func testIsUsableWithTheLargestText() throws {
        launch(language: "en", arguments: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
        assertMenu(["Photos", "Calendar", "Map", "Albums", "More"])
        try app.performAccessibilityAudit(for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait])
    }

    private func launch(language: String, arguments: [String] = []) {
        app.launchArguments = ["-AppleLanguages", "(\(language))", "-fakePhotoAccess", "full"] + arguments
        app.launch()
    }

    /// 더보기에서 연 화면에서는 뒤로 단추의 이름도 자리의 이름이다.
    private func menuButton(_ name: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label == %@ AND identifier != 'BackButton'", name)).element
    }

    private func openMore(_ name: String) {
        app.buttons["더보기"].tap()
        app.buttons[name].tap()
    }

    private func assertMenu(_ names: [String]) {
        XCTAssertTrue(app.navigationBars[names[0]].waitForExistence(timeout: 30))
        for name in names {
            XCTAssertTrue(app.buttons[name].isHittable, name)
        }
        XCTAssertTrue(app.buttons[names[0]].isSelected)
        XCTAssertFalse(app.buttons[names[1]].isSelected)
    }
}
