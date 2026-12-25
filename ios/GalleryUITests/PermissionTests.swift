import XCTest

/// 묻고 답하는 것은 진짜 권한으로 보고, 나머지는 가짜로 본다.
@MainActor final class PermissionTests: XCTestCase {
    private let app = XCUIApplication()
    private let systemAlert = XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testAsksOnlyAfterTheButtonAndOpensPhotos() {
        app.resetAuthorizationStatus(for: .photos)
        launch(language: "ko")
        XCTAssertTrue(app.staticTexts["사진을 보려면 사진 권한을 허용해 주세요"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.buttons["달력"].exists)
        XCTAssertFalse(systemAlert.exists)

        app.buttons["허용"].tap()
        answer(at: 1)
        XCTAssertTrue(app.navigationBars["사진"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.buttons["고른 사진 바꾸기"].exists)
    }

    func testOffersSettingsAfterDenyingAndAfterOpeningAgain() {
        app.resetAuthorizationStatus(for: .photos)
        launch(language: "en")
        XCTAssertTrue(app.buttons["Allow"].waitForExistence(timeout: 30))
        app.buttons["Allow"].tap()
        answer(at: 2)
        XCTAssertTrue(app.buttons["Open settings"].waitForExistence(timeout: 30))

        app.terminate()
        app.launch()
        XCTAssertTrue(app.buttons["Open settings"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.buttons["Allow"].exists)
    }

    func testRestrictedHasNothingToPress() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "restricted"])
        XCTAssertTrue(app.staticTexts["이 기기에서는 사진을 볼 수 없어요"].waitForExistence(timeout: 30))
        XCTAssertEqual(app.buttons.count, 0)
    }

    func testPickingPhotosFillsTheEmptyScreen() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "partial", "-fakePickedPhotos", "0"])
        XCTAssertTrue(app.staticTexts["아직 고른 사진이 없어요"].waitForExistence(timeout: 30))
        XCTAssertTrue(app.buttons["달력"].exists)

        app.buttons["사진 고르기"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 3장 ·"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["고른 사진 바꾸기"].isHittable)
    }

    func testIsUsableWithTheLargestText() throws {
        let largest = ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"]
        let states = [
            (["notAsked"], "Allow access to your photos to see them here"),
            (["denied"], "In Settings, allow this app to access your photos."),
            (["restricted"], "Photos can’t be shown on this device"),
            (["partial", "-fakePickedPhotos", "0"], "No photos selected yet"),
            (["partial", "-fakePickedPhotos", "1234"], "1,234 selected photos ·"),
        ]
        for (state, text) in states {
            launch(language: "en", arguments: largest + ["-fakePhotoAccess"] + state)
            XCTAssertTrue(app.staticTexts[text].waitForExistence(timeout: 30), text)
            try app.performAccessibilityAudit(for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait])
        }
    }

    func testReturningWithFewerPhotosKeepsTheScreen() {
        let fewer = ["-fakePhotoAccessAfterReturn", "partial", "-fakePickedPhotos", "12"]
        launch(language: "ko", arguments: ["-fakePhotoAccess", "full"] + fewer)
        app.buttons["달력"].tap()
        XCTAssertTrue(app.navigationBars["달력"].waitForExistence(timeout: 30))

        leaveAndReturn()
        XCTAssertTrue(app.navigationBars["달력"].waitForExistence(timeout: 10))
        app.buttons["사진"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 12장 ·"].waitForExistence(timeout: 10))
    }

    func testReturningWithoutAccessLeavesNoPhotos() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "full", "-fakePhotoAccessAfterReturn", "denied"])
        XCTAssertTrue(app.navigationBars["사진"].waitForExistence(timeout: 30))

        leaveAndReturn()
        XCTAssertTrue(app.buttons["설정 열기"].waitForExistence(timeout: 10))
        XCTAssertFalse(app.buttons["달력"].exists)
    }

    private func leaveAndReturn() {
        XCUIDevice.shared.press(.home)
        XCTAssertTrue(app.wait(for: .runningBackground, timeout: 10))
        app.activate()
    }

    private func launch(language: String, arguments: [String] = []) {
        app.launchArguments = ["-AppleLanguages", "(\(language))"] + arguments
        app.launch()
    }

    /// 창의 글은 기기의 언어를 따르므로 자리로 고른다. 위에서부터 일부, 전체, 거절이다.
    private func answer(at index: Int) {
        XCTAssertTrue(systemAlert.waitForExistence(timeout: 30))
        XCTAssertEqual(systemAlert.buttons.count, 3)
        systemAlert.buttons.element(boundBy: index).tap()
    }
}
