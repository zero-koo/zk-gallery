import XCTest

final class LaunchTests: XCTestCase {
    override func setUp() {
        continueAfterFailure = false
    }

    @MainActor func testOpensInKorean() {
        assertOpens(language: "ko", title: "사진")
    }

    @MainActor func testOpensInEnglish() {
        assertOpens(language: "en", title: "Photos")
    }

    @MainActor private func assertOpens(language: String, title: String) {
        let app = XCUIApplication()
        app.launchArguments = ["-AppleLanguages", "(\(language))"]
        app.launch()

        XCTAssertTrue(app.navigationBars[title].waitForExistence(timeout: 30))
    }
}
