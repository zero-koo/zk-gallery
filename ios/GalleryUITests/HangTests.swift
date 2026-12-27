import XCTest

/// 누른 직후 앱이 멈춰도 누름을 받는다. 멈춘 사이에 손을 뗀 것을 앱은 늦게 안다.
@MainActor final class HangTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testATouchInTheGridOpensThePhoto() {
        launch()
        app.photos.element(boundBy: 4).tap()
        XCTAssertTrue(app.buttons["정보"].appears())
    }

    /// 길게 누른 것으로 치는 0.5초를 막 넘겨 풀리면, 손을 뗀 것과 다 센 것이 거의 함께 온다. 어긋나는 것은 가끔이라 여러 번 누른다.
    func testAShortTouchIsNotALongPress() {
        launch(hang: 0.52)
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.element(boundBy: 9).tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        let photo = app.photos.element(boundBy: 4).coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        for _ in 0..<8 {
            photo.tap()
            XCTAssertTrue(app.navigationBars["2장 고름"].appears())
            // 길게 누른 것으로 받으면 고른 채로 남는다.
            photo.tap()
            XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        }
    }

    func testATouchOnTheFilmstripTurnsThePhoto() {
        launch()
        app.photos.element(boundBy: 4).tap()
        let strip = app.otherElements["앞뒤 사진"].firstMatch
        XCTAssertTrue(strip.appears())
        let seen = strip.value as? String
        strip.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.5)).tap()
        XCTAssertTrue(eventually { strip.value as? String != seen })
    }

    func testAPhotoInTheMapPanelOpens() {
        launch(["-fakePlaces", "cities"])
        app.buttons["지도"].tap()
        XCTAssertTrue(app.buttons["시작"].appears())
        app.buttons["시작"].tap()
        let pin = app.otherElements["지도"].children(matching: .button).firstMatch
        XCTAssertTrue(pin.appears())
        pin.tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.buttons["정보"].appears())
    }

    /// 스위치는 1초 넘게 멈출 때보다 0.1초쯤 멈출 때 누름을 더 잘 잃었다.
    func testATouchOnASwitchTurnsIt() {
        launch(hang: 0.1)
        app.buttons["더보기"].tap()
        app.buttons["설정"].tap()
        let places = app.switches.matching(NSPredicate(format: "label BEGINSWITH '찍은 곳 읽기'")).firstMatch.switches.firstMatch
        XCTAssertTrue(places.appears())
        places.tap()
        XCTAssertTrue(app.alerts.buttons["취소"].appears())
        app.alerts.buttons["취소"].tap()
        XCTAssertTrue(app.alerts.firstMatch.disappears())

        app.swipeUp(velocity: .slow)
        let crashLog = app.switches.matching(NSPredicate(format: "label BEGINSWITH '오류 기록 남기기'")).firstMatch.switches.firstMatch
        for value in ["1", "0", "1", "0"] {
            crashLog.tap()
            XCTAssertTrue(eventually { crashLog.value as? String == value })
        }
    }

    private func launch(_ arguments: [String] = [], hang: Double = 1.3) {
        app.launchArguments =
            ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-fakePhotoAccess", "full", "-fakePhotos", "300", "-fakeHang", "\(hang)"]
            + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}
