import XCTest

@MainActor final class ViewerTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testTurnsPagesAndClosesOntoThePhotoInTheGrid() {
        open()
        let first = strip
        app.swipeLeft()
        XCTAssertTrue(eventually { strip != first })

        let handle = app.otherElements["앞뒤 사진"].firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))
        for _ in 0..<4 { handle.press(forDuration: 0.05, thenDragTo: handle.withOffset(CGVector(dx: -250, dy: 0))) }
        XCTAssertTrue(app.buttons["정보"].isHittable)
        let seen = strip
        app.swipeDown()

        XCTAssertTrue(app.buttons["정보"].disappears())
        XCTAssertTrue(app.photos.matching(NSPredicate(format: "label == %@", seen)).firstMatch.isHittable)
    }

    /// 전체 화면이 그려지기 전에 누른 것은 뒤의 격자가 받는다.
    func testSelectTappedWhileOpeningDoesNotStartSelecting() throws {
        launch(["-fakeStall", "0.1"])
        // 고르기의 왼쪽 끝은 전체 화면의 단추가 놓이지 않는 곳이다. 늦게 닿아도 다른 것이 열리지 않는다.
        try app.tapTogether(app.photos.element(boundBy: 1), app.buttons["고르기"], secondAt: 0.05)
        XCTAssertTrue(eventually { !app.photos.firstMatch.isHittable })
        app.swipeDown()
        XCTAssertTrue(eventually { app.photos.firstMatch.isHittable })
        XCTAssertTrue(app.buttons["고르기"].exists)
    }

    /// 시스템의 전환은 이렇게 빠른 쓸기를 받지 않는다.
    func testClosesWithAFastSwipe() {
        open()
        let seen = strip
        app.swipeDown(velocity: 4000)
        XCTAssertTrue(app.buttons["정보"].disappears())
        XCTAssertTrue(app.photos.matching(NSPredicate(format: "label == %@", seen)).firstMatch.isHittable)
    }

    func testAZoomedPhotoMovesInsteadOfTurningOrClosing() {
        open()
        let first = strip
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).doubleTap()
        sleep(1)
        app.swipeLeft(velocity: .slow)
        app.swipeDown(velocity: .slow)
        app.swipeDown(velocity: 4000)
        XCTAssertEqual(strip, first)

        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).doubleTap()
        sleep(1)
        app.swipeLeft()
        XCTAssertTrue(eventually { strip != first })
    }

    func testDeletingShowsTheNextPhoto() {
        open(photo: 4)
        // 올해가 아닌 사진에는 요일이 없다.
        let date = app.staticTexts.matching(NSPredicate(format: "label MATCHES '.*[0-9]+월 [0-9]+일.*'")).firstMatch
        XCTAssertTrue(date.appears())
        let before = date.label
        app.buttons["지우기"].tap()
        XCTAssertTrue(eventually { date.exists && date.label != before })
    }

    func testCancellingDeletingStaysAndSaysSo() {
        open(["-fakeCancelsDeleting", "YES", "-fakeStaysShown", "YES"])
        let first = strip
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.staticTexts["사진을 지우지 않았어요"].appears())
        XCTAssertEqual(strip, first)
    }

    func testLeavesAnEmptyPageWhenThePhotoIsDeletedElsewhere() {
        open(["-fakeOriginals", "deleted"], waitingFor: "뒤로")
        XCTAssertTrue(app.staticTexts["더 이상 없는 사진이에요"].appears())
        XCTAssertFalse(app.buttons["지우기"].exists)
        app.swipeLeft()
        XCTAssertTrue(app.buttons["지우기"].appears())
    }

    /// 넘긴 사진과 그 앞의 사진이 함께 없어지면 남은 사진의 번호가 당겨진다.
    func testStaysOnAPhotoDeletedElsewhereWhileTurningToIt() throws {
        openLosingTheNextPhoto()
        let window = app.window.frame
        let from = CGPoint(x: window.midX + 80, y: window.midY)
        try turnAndHold(from: from, to: CGPoint(x: from.x - window.width * 0.6, y: from.y))
    }

    func testStaysOnAPhotoDeletedElsewhereWhileHoldingTheFilmstrip() throws {
        openLosingTheNextPhoto()
        let strip = app.otherElements["앞뒤 사진"].firstMatch.frame
        try turnAndHold(from: CGPoint(x: strip.midX, y: strip.midY), to: CGPoint(x: strip.midX - 40, y: strip.midY))
    }

    /// 처음 연 사진은 295 이고 다음이 294 다.
    private func openLosingTheNextPhoto() {
        open(["-fakeGoneWhenReading", "293,299,298,297,294"])
        // 열리는 움직임이 끝나기 전의 손짓은 큰 사진이 받지 못한다.
        XCTAssertTrue(eventually { app.otherElements["앞뒤 사진"].firstMatch.isStill })
    }

    /// 손을 댄 채 목록이 바뀌기를 기다렸다가 뗀다.
    private func turnAndHold(from: CGPoint, to: CGPoint) throws {
        let gone = app.staticTexts["더 이상 없는 사진이에요"]
        try app.touch([[(0, from), (0.1, from), (0.6, to), (4, to)]]) { XCTAssertTrue(gone.appears()) }
        // 손을 뗀 뒤에 다른 사진으로 미끄러지지 않는다.
        sleep(1)
        XCTAssertTrue(gone.exists)
    }

    func testFavoriteIsAlsoInTheGrid() {
        open(photo: 1)
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(eventually { app.switches["즐겨찾기"].value as? String == "1" })
        app.buttons["뒤로"].tap()
        XCTAssertTrue(eventually { app.photos.element(boundBy: 1).label.hasSuffix(", 즐겨찾기") })
    }

    func testSaysWhileReceivingTheOriginal() {
        open(["-fakeOriginals", "receiving"])
        let receiving = app.descendants(matching: .any)["iCloud 에서 원본을 받는 중"].firstMatch
        XCTAssertTrue(receiving.appears())
        XCTAssertEqual(receiving.value as? String, "40%")
        // 받는 동안에도 닫을 수 있다.
        app.buttons["뒤로"].tap()
        XCTAssertTrue(app.buttons["정보"].disappears())
    }

    func testOffersToTryAgainWhenTheOriginalDoesNotCome() {
        open(["-fakeOriginals", "notReceived"])
        XCTAssertTrue(app.staticTexts["원본을 받지 못했어요"].appears())
        app.buttons["다시 시도"].tap()
        XCTAssertTrue(app.staticTexts["원본을 받지 못했어요"].disappears())
    }

    func testHidesThePhotoWhileTheScreenIsRecorded() {
        open(["-fakeCapture", "YES"], waitingFor: "뒤로")
        XCTAssertTrue(app.staticTexts["화면을 녹화하거나 공유하는 동안에는 사진을 가려요"].exists)
        XCTAssertFalse(app.buttons["공유"].isHittable)
        XCTAssertTrue(isBlack(at: CGPoint(x: 0.5, y: 0.4)))
        app.buttons["뒤로"].firstMatch.tap()
        XCTAssertTrue(app.buttons["뒤로"].firstMatch.disappears())
    }

    func testSharesTheOriginalAndComesBack() {
        open()
        app.buttons["공유"].tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].appears())
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.1)).tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].disappears())
        XCTAssertTrue(app.buttons["공유"].isEnabled)
    }

    func testHidesTheButtonsWithATap() {
        open()
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        XCTAssertTrue(app.buttons["정보"].disappears())
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        XCTAssertTrue(app.buttons["정보"].appears())
    }

    func testIsUsableWithTheLargestText() throws {
        open(["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
        XCTAssertTrue(app.switches["즐겨찾기"].isHittable)
        for name in ["뒤로", "정보", "공유", "지우기"] { XCTAssertTrue(app.buttons[name].isHittable, name) }
        app.buttons["정보"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'HEIC'")).firstMatch.appears())
    }

    /// 띠가 읽는, 보고 있는 사진.
    private var strip: String { app.otherElements["앞뒤 사진"].firstMatch.value as? String ?? "" }

    /// 다섯째 사진 앞뒤로 날이 바뀌어, 넘기면 날짜가 달라진다.
    private func open(_ arguments: [String] = [], photo: Int = 4, waitingFor button: String = "정보") {
        launch(arguments)
        app.photos.element(boundBy: photo).tap()
        XCTAssertTrue(app.buttons[button].firstMatch.appears())
    }

    private func launch(_ arguments: [String] = []) {
        app.launchArguments =
            ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-fakePhotoAccess", "full", "-fakePhotos", "300"] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }

    private func isBlack(at place: CGPoint) -> Bool {
        guard let screen = app.screenshot().image.cgImage,
            let spot = screen.cropping(
                to: CGRect(x: place.x * CGFloat(screen.width), y: place.y * CGFloat(screen.height), width: 1, height: 1))
        else { return false }
        var pixel: [UInt8] = [255, 255, 255, 255]
        let context = CGContext(
            data: &pixel, width: 1, height: 1, bitsPerComponent: 8, bytesPerRow: 4, space: CGColorSpaceCreateDeviceRGB(),
            bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)
        context?.draw(spot, in: CGRect(x: 0, y: 0, width: 1, height: 1))
        return pixel[..<3].allSatisfy { $0 < 8 }
    }
}
