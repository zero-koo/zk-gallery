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
        XCTAssertTrue(wait { self.strip != first })

        let handle = app.otherElements["앞뒤 사진"].firstMatch.coordinate(withNormalizedOffset: CGVector(dx: 0.8, dy: 0.5))
        for _ in 0..<4 { handle.press(forDuration: 0.05, thenDragTo: handle.withOffset(CGVector(dx: -250, dy: 0))) }
        XCTAssertTrue(app.buttons["정보"].isHittable)
        let seen = strip
        app.swipeDown()

        XCTAssertTrue(app.buttons["정보"].waitForNonExistence(timeout: 5))
        XCTAssertTrue(app.photos.matching(NSPredicate(format: "label == %@", seen)).firstMatch.isHittable)
    }

    func testAZoomedPhotoMovesInsteadOfTurningOrClosing() {
        open()
        let first = strip
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).doubleTap()
        sleep(1)
        app.swipeLeft(velocity: .slow)
        app.swipeDown(velocity: .slow)
        XCTAssertEqual(strip, first)

        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).doubleTap()
        sleep(1)
        app.swipeLeft()
        XCTAssertTrue(wait { self.strip != first })
    }

    func testDeletingShowsTheNextPhoto() {
        open(photo: 4)
        let before = app.staticTexts.matching(NSPredicate(format: "label CONTAINS '일 '")).firstMatch.label
        app.buttons["지우기"].tap()
        XCTAssertTrue(wait { self.app.staticTexts.matching(NSPredicate(format: "label CONTAINS '일 '")).firstMatch.label != before })
    }

    func testCancellingDeletingStaysAndSaysSo() {
        open(["-fakeCancelsDeleting", "YES"])
        let first = strip
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.staticTexts["사진을 지우지 않았어요"].waitForExistence(timeout: 2))
        XCTAssertEqual(strip, first)
    }

    func testLeavesAnEmptyPageWhenThePhotoIsDeletedElsewhere() {
        open(["-fakeOriginals", "deleted"], waitingFor: "뒤로")
        XCTAssertTrue(app.staticTexts["더 이상 없는 사진이에요"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.buttons["지우기"].exists)
        app.swipeLeft()
        XCTAssertTrue(app.buttons["지우기"].waitForExistence(timeout: 5))
    }

    func testFavoriteIsAlsoInTheGrid() {
        open(photo: 1)
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(wait { self.app.switches["즐겨찾기"].value as? String == "1" })
        app.buttons["뒤로"].tap()
        XCTAssertTrue(wait { self.app.photos.element(boundBy: 1).label.hasSuffix(", 즐겨찾기") })
    }

    func testSaysWhileReceivingTheOriginal() {
        open(["-fakeOriginals", "receiving"])
        let receiving = app.descendants(matching: .any)["iCloud 에서 원본을 받는 중"].firstMatch
        XCTAssertTrue(receiving.waitForExistence(timeout: 5))
        XCTAssertEqual(receiving.value as? String, "40%")
        // 받는 동안에도 닫을 수 있다.
        app.buttons["뒤로"].tap()
        XCTAssertTrue(app.buttons["정보"].waitForNonExistence(timeout: 5))
    }

    func testOffersToTryAgainWhenTheOriginalDoesNotCome() {
        open(["-fakeOriginals", "notReceived"])
        XCTAssertTrue(app.staticTexts["원본을 받지 못했어요"].waitForExistence(timeout: 5))
        app.buttons["다시 시도"].tap()
        XCTAssertTrue(app.staticTexts["원본을 받지 못했어요"].waitForNonExistence(timeout: 5))
    }

    func testHidesThePhotoWhileTheScreenIsRecorded() {
        open(["-fakeCapture", "YES"], waitingFor: "뒤로")
        XCTAssertTrue(app.staticTexts["화면을 녹화하거나 공유하는 동안에는 사진을 가려요"].exists)
        XCTAssertFalse(app.buttons["공유"].isHittable)
        XCTAssertTrue(isBlack(at: CGPoint(x: 0.5, y: 0.4)))
        app.buttons["뒤로"].firstMatch.tap()
        XCTAssertTrue(app.buttons["뒤로"].firstMatch.waitForNonExistence(timeout: 5))
    }

    func testSharesTheOriginalAndComesBack() {
        open()
        app.buttons["공유"].tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].waitForExistence(timeout: 10))
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.1)).tap()
        XCTAssertTrue(app.otherElements["ActivityListView"].waitForNonExistence(timeout: 5))
        XCTAssertTrue(app.buttons["공유"].isEnabled)
    }

    func testHidesTheButtonsWithATap() {
        open()
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        XCTAssertTrue(app.buttons["정보"].waitForNonExistence(timeout: 5))
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
        XCTAssertTrue(app.buttons["정보"].waitForExistence(timeout: 5))
    }

    func testIsUsableWithTheLargestText() throws {
        open(["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
        XCTAssertTrue(app.switches["즐겨찾기"].isHittable)
        for name in ["뒤로", "정보", "공유", "지우기"] { XCTAssertTrue(app.buttons[name].isHittable, name) }
        app.buttons["정보"].tap()
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS 'HEIC'")).firstMatch.waitForExistence(timeout: 5))
    }

    /// 띠가 읽는, 보고 있는 사진.
    private var strip: String { app.otherElements["앞뒤 사진"].firstMatch.value as? String ?? "" }

    /// 다섯째 사진 앞뒤로 날이 바뀌어, 넘기면 날짜가 달라진다.
    private func open(_ arguments: [String] = [], photo: Int = 4, waitingFor button: String = "정보") {
        app.launchArguments =
            ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-fakePhotoAccess", "full", "-fakePhotos", "300"] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.waitForExistence(timeout: 30))
        app.photos.element(boundBy: photo).tap()
        XCTAssertTrue(app.buttons[button].firstMatch.waitForExistence(timeout: 10))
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

    private func wait(_ condition: @escaping () -> Bool) -> Bool {
        let expectation = XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in condition() }, object: nil)
        return XCTWaiter.wait(for: [expectation], timeout: 15) == .completed
    }
}
