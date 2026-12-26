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
        XCTAssertTrue(app.staticTexts["사진을 보려면 사진 권한을 허용해 주세요"].appears())
        XCTAssertFalse(app.buttons["달력"].exists)
        XCTAssertFalse(systemAlert.exists)

        app.buttons["허용"].tap()
        answer(at: 1)
        XCTAssertTrue(app.buttons["달력"].appears())
        XCTAssertFalse(app.buttons["고른 사진 바꾸기"].exists)
    }

    func testOffersSettingsAfterDenyingAndAfterOpeningAgain() {
        app.resetAuthorizationStatus(for: .photos)
        launch(language: "en")
        XCTAssertTrue(app.buttons["Allow"].appears())
        app.buttons["Allow"].tap()
        answer(at: 2)
        XCTAssertTrue(app.buttons["Open settings"].appears())

        app.terminate()
        app.launch()
        XCTAssertTrue(app.buttons["Open settings"].appears())
        XCTAssertFalse(app.buttons["Allow"].exists)
    }

    func testRestrictedHasNothingToPress() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "restricted"])
        XCTAssertTrue(app.staticTexts["이 기기에서는 사진을 볼 수 없어요"].appears())
        XCTAssertEqual(app.buttons.count, 0)
    }

    func testPickingPhotosFillsTheEmptyScreen() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "partial", "-fakePhotos", "0"])
        XCTAssertTrue(app.staticTexts["아직 고른 사진이 없어요"].appears())
        XCTAssertTrue(app.buttons["달력"].exists)

        app.buttons["사진 고르기"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 3장 ·"].appears())
        XCTAssertTrue(app.buttons["고른 사진 바꾸기"].isHittable)
    }

    func testTheTitleStaysClearAfterAnotherTab() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "partial", "-fakePhotos", "300"])
        XCTAssertTrue(app.buttons["고른 사진 바꾸기"].appears())
        XCTAssertTrue(eventually { titleContrast() > 0.5 })

        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
        app.buttons["사진"].tap()
        XCTAssertTrue(app.buttons["고른 사진 바꾸기"].appears())
        XCTAssertTrue(eventually { titleContrast() > 0.5 }, "\(titleContrast())")
    }

    func testIsUsableWithTheLargestText() throws {
        let largest = ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"]
        let states = [
            (["notAsked"], "Allow access to your photos to see them here"),
            (["denied"], "In Settings, allow this app to access your photos."),
            (["restricted"], "Photos can’t be shown on this device"),
            (["partial", "-fakePhotos", "0"], "No photos selected yet"),
            (["partial", "-fakePhotos", "1234"], "1,234 selected photos ·"),
        ]
        for (state, text) in states {
            launch(language: "en", arguments: largest + ["-fakePhotoAccess"] + state)
            XCTAssertTrue(app.staticTexts[text].appears(), text)
            try app.performAccessibilityAudit(for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait])
        }
    }

    func testReturningWithFewerPhotosKeepsTheScreen() {
        let fewer = ["-fakePhotoAccessAfterReturn", "partial", "-fakePhotos", "12"]
        launch(language: "ko", arguments: ["-fakePhotoAccess", "full"] + fewer)
        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())

        leaveAndReturn()
        // 돌아오는 도중에 누르면 아무것도 눌리지 않는다.
        XCTAssertTrue(eventually { app.buttons["사진"].isHittable })
        XCTAssertTrue(app.navigationBars["앨범"].exists)
        app.buttons["사진"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 12장 ·"].appears())
    }

    func testReturningWithoutAccessLeavesNoPhotos() {
        launch(language: "ko", arguments: ["-fakePhotoAccess", "full", "-fakePhotoAccessAfterReturn", "denied"])
        XCTAssertTrue(app.navigationBars["사진"].appears())

        leaveAndReturn()
        XCTAssertTrue(app.buttons["설정 열기"].appears())
        XCTAssertFalse(app.buttons["달력"].exists)
    }

    /// 큰 제목에서 가장 밝은 점과 어두운 점의 차이. 흐려지면 0 에 가깝다.
    private func titleContrast() -> Double {
        guard let picture = app.navigationBars.firstMatch.staticTexts.firstMatch.screenshot().image.cgImage else { return 0 }
        let context = CGContext(
            data: nil, width: picture.width, height: picture.height, bitsPerComponent: 8, bytesPerRow: picture.width,
            space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)
        guard let context, let data = context.data else { return 0 }
        context.draw(picture, in: CGRect(x: 0, y: 0, width: picture.width, height: picture.height))
        return withExtendedLifetime(context) {
            let points = UnsafeRawBufferPointer(start: data, count: picture.width * picture.height)
            return Double((points.max() ?? 0) - (points.min() ?? 0)) / 255
        }
    }

    private func leaveAndReturn() {
        XCUIDevice.shared.press(.home)
        XCTAssertTrue(eventually { app.state != .runningForeground })
        app.activate()
    }

    private func launch(language: String, arguments: [String] = []) {
        app.launchArguments = ["-AppleLanguages", "(\(language))"] + arguments
        app.launch()
    }

    /// 창의 글은 기기의 언어를 따르므로 자리로 고른다. 위에서부터 일부, 전체, 거절이다.
    private func answer(at index: Int) {
        XCTAssertTrue(systemAlert.appears())
        XCTAssertEqual(systemAlert.buttons.count, 3)
        systemAlert.buttons.element(boundBy: index).tap()
    }
}
