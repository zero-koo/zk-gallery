import XCTest

@MainActor final class SettingsTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testTheThemeAndColumnsStayAfterReopening() throws {
        launch()
        // 기기가 어느 쪽이든 그 반대를 골라야 앱이 고른 것인지 안다.
        let deviceIsDark = try brightness() < 0.5
        let other = deviceIsDark ? "라이트" : "다크"
        openMore("설정")
        app.buttons[other].tap()
        XCTAssertTrue(isShown(dark: !deviceIsDark))
        app.buttons["2열"].tap()

        reopen()
        XCTAssertTrue(isShown(dark: !deviceIsDark))
        XCTAssertEqual(app.photos.firstMatch.frame.width, (app.frame.width - 64) / 2, accuracy: 2)
        openMore("설정")
        XCTAssertTrue(eventually { app.buttons[other].isSelected })
        XCTAssertTrue(eventually { app.buttons["2열"].isSelected })

        app.buttons["기기 설정"].tap()
        XCTAssertTrue(isShown(dark: deviceIsDark))
    }

    func testTheMapFollowsTheSwitch() {
        launch()
        app.buttons["지도"].tap()
        XCTAssertTrue(app.buttons["시작"].appears())

        openMore("설정")
        toggle("찍은 곳 읽기").tap()
        XCTAssertTrue(app.alerts.buttons["취소"].appears())
        app.alerts.buttons["취소"].tap()
        XCTAssertTrue(isSwitched("찍은 곳 읽기", on: false))
        toggle("찍은 곳 읽기").tap()
        app.alerts.buttons["시작"].tap()
        XCTAssertTrue(isSwitched("찍은 곳 읽기", on: true))
        app.buttons["지도"].firstMatch.tap()
        XCTAssertTrue(app.buttons["시작"].disappears())

        openMore("설정")
        toggle("찍은 곳 읽기").tap()
        XCTAssertTrue(isSwitched("찍은 곳 읽기", on: false))
        app.navigationBars.buttons["BackButton"].tap()
        XCTAssertTrue(app.buttons["시작"].appears())
    }

    func testTheCrashLogIsShownAndDeletedWhenTurnedOff() {
        launch()
        openMore("설정")
        reveal(toggle("오류 기록 남기기")).tap()
        reveal(row("오류 기록 보기")).tap()
        XCTAssertTrue(app.staticTexts["남은 오류 기록이 없어요"].appears())
        XCTAssertFalse(app.buttons["공유"].exists)

        app.launchArguments += ["-fakeCrash", "YES"]
        reopen()
        openMore("설정")
        reveal(row("오류 기록 보기")).tap()
        XCTAssertTrue(app.staticTexts["exception=6 signal=5"].appears())
        XCTAssertTrue(eventually { app.buttons["공유"].isHittable })
        app.navigationBars.buttons["BackButton"].tap()

        reveal(toggle("오류 기록 남기기")).tap()
        XCTAssertTrue(app.alerts.buttons["끄기"].appears())
        app.alerts.buttons["끄기"].tap()
        XCTAssertTrue(isSwitched("오류 기록 남기기", on: false))
        XCTAssertTrue(row("오류 기록 보기").disappears())
    }

    func testPickingFromTheMenuLeavesThePageInside() {
        launch()
        openMore("앱 정보")
        row("개인정보 안내").tap()
        XCTAssertTrue(app.navigationBars["개인정보 안내"].appears())

        openMore("앱 정보")
        XCTAssertTrue(app.navigationBars["앱 정보"].appears())

        row("오픈소스 라이선스").tap()
        XCTAssertTrue(app.navigationBars["오픈소스 라이선스"].appears())
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'SIL OPEN FONT LICENSE'")).firstMatch.appears())
        openMore("설정")
        XCTAssertTrue(app.navigationBars["설정"].appears())
        app.buttons["사진"].firstMatch.tap()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }

    func testIsUsableWithTheLargestText() throws {
        for screen in ["Trash", "Settings", "About"] {
            launch(language: "en", arguments: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
            openMore(screen, from: "More")
            try audit(screen)
        }
        for page in ["Privacy", "Open source licenses"] {
            row(page).tap()
            try audit(page)
            app.navigationBars.buttons["BackButton"].tap()
        }
    }

    private func audit(_ screen: String) throws {
        XCTAssertTrue(app.navigationBars[screen].appears())
        try app.performAccessibilityAudit(for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait])
    }

    private func launch(language: String = "ko", arguments: [String] = []) {
        app.launchArguments = ["-AppleLanguages", "(\(language))", "-fakePhotoAccess", "full", "-fakePhotos", "60"] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }

    private func reopen() {
        app.terminate()
        app.launchArguments += ["-keepsSettings", "YES"]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }

    private func openMore(_ name: String, from more: String = "더보기") {
        app.buttons[more].tap()
        // 안쪽 화면에서는 뒤로 단추의 이름도 연 화면의 이름이다.
        app.buttons.matching(NSPredicate(format: "label == %@ AND identifier != 'BackButton'", name)).firstMatch.tap()
    }

    /// 줄은 이름과 설명을 함께 읽는다.
    private func row(_ name: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch
    }

    /// 줄의 가운데를 누르면 켜지지 않는다. 스위치만 듣는다.
    private func toggle(_ name: String) -> XCUIElement {
        app.switches.matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch.switches.firstMatch
    }

    private func isSwitched(_ name: String, on: Bool) -> Bool {
        eventually { toggle(name).value as? String == (on ? "1" : "0") }
    }

    /// 메뉴에 가리지 않을 때까지 올린다.
    private func reveal(_ element: XCUIElement) -> XCUIElement {
        let menu = app.buttons["더보기"].frame.minY
        XCTAssertTrue(
            eventually {
                if element.exists, element.frame.maxY < menu { return true }
                app.swipeUp()
                return false
            })
        return element
    }

    private func isShown(dark: Bool) -> Bool {
        eventually { (try? brightness()).map { dark ? $0 < 0.2 : $0 > 0.8 } ?? false }
    }

    /// 화면 왼쪽 가장자리의 밝기. 바탕만 있는 자리다.
    private func brightness() throws -> CGFloat {
        let image = try XCTUnwrap(XCUIScreen.main.screenshot().image.cgImage)
        let spot = try XCTUnwrap(image.cropping(to: CGRect(x: 4, y: image.height / 2, width: 4, height: 4)))
        var gray: UInt8 = 0
        let context = CGContext(
            data: &gray, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 1,
            space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)
        try XCTUnwrap(context).draw(spot, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        return CGFloat(gray) / 255
    }
}
