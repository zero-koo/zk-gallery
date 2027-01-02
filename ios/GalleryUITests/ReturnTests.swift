import XCTest
import notify

/// iOS 가 앱을 끝냈다가 되살린 때와 창의 모양이 바뀐 때에 보던 자리가 남는지 본다.
@MainActor final class ReturnTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    override func tearDown() async throws {
        XCUIDevice.shared.orientation = .portrait
    }

    func testComesBackToThePhotoOfTheDayAndItsPanel() {
        launch(["-fakePhotos", "300"])
        app.buttons["달력"].tap()
        let days = app.buttons.matching(NSPredicate(format: "label ENDSWITH '일, 사진 7장'"))
        XCTAssertTrue(days.firstMatch.appears())
        // 앞의 날은 화면 밖에 미리 놓인 달의 것일 수 있다. 달력은 끝에서 열려 마지막 날은 늘 보인다.
        days.element(boundBy: days.count - 1).tap()
        XCTAssertTrue(app.photos.element(boundBy: 5).appears())
        app.photos.element(boundBy: 5).tap()
        XCTAssertTrue(app.buttons["정보"].appears())
        app.buttons["정보"].tap()
        let file = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'IMG_'")).firstMatch
        XCTAssertTrue(file.appears())
        let name = file.label

        dieAndComeBack()
        XCTAssertTrue(app.staticTexts[name].appears())
        app.swipeDown(velocity: .fast)
        XCTAssertTrue(app.buttons["뒤로"].firstMatch.appears())
        app.buttons["뒤로"].firstMatch.tap()
        XCTAssertTrue(app.buttons["정보"].disappears())
        XCTAssertEqual(app.photos.count, 7)
    }

    /// 두 장씩 든 날 가운데 보던 날이 없어졌다. 그다음에 있던 날의 사진을 연다.
    func testOpensTheNextPhotoWhenTheSeenOneIsGone() {
        launch(["-fakePhotoDays", "0,1,2,3,4,5"])
        XCTAssertTrue(app.photos.firstMatch.appears())
        app.photos.element(boundBy: 4).tap()
        XCTAssertTrue(app.buttons["정보"].appears())

        dieAndComeBack(["-fakePhotoAccess", "partial", "-fakePhotoDays", "0,1,3,4,5"])
        XCTAssertTrue(app.buttons["정보"].appears())
        app.buttons["정보"].tap()
        XCTAssertTrue(app.staticTexts["IMG_10030.HEIC"].appears())
    }

    func testKeepsThePlaceAndTheChoiceThroughTurningAndDying() throws {
        launch(["-fakePhotos", "300"])
        XCTAssertTrue(app.photos.firstMatch.appears())
        app.swipeUp()
        app.swipeUp()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        let middle = app.photos.allElementsBoundByIndex.filter(\.isHittable)
        middle[middle.count / 2].tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        middle[middle.count / 2 + 1].tap()
        XCTAssertTrue(app.navigationBars["2장 고름"].appears())
        let seen = Set(try seenPhotos().prefix(3))

        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        XCTAssertTrue(app.navigationBars["2장 고름"].exists)
        XCTAssertTrue(eventually { (try? seenPhotos().prefix(8)).map { !seen.isDisjoint(with: $0) } == true })

        dieAndComeBack()
        XCTAssertTrue(app.navigationBars["2장 고름"].appears())
        XCTAssertTrue(eventually { (try? seenPhotos().prefix(8)).map { !seen.isDisjoint(with: $0) } == true })
    }

    /// 가로에서 넘긴 뒤 세로로 돌려 사진이 다 들어간 채 끝났다. 맨 위를 보던 것이다.
    func testComesBackToTheTopWhenEveryPhotoWasSeen() {
        launch(["-fakePhotos", "15"])
        XCTAssertTrue(app.photos.firstMatch.appears())
        let top = app.photos.firstMatch.frame.minY
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height && app.photos.firstMatch.isStill })
        let first = app.photos.firstMatch.frame.minY
        app.dragUp()
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill })
        XCTAssertLessThan(app.photos.firstMatch.frame.minY, first)
        XCUIDevice.shared.orientation = .portrait
        XCTAssertTrue(eventually { app.showsEveryPhoto(of: 15) })

        dieAndComeBack(["-fakePhotos", "60"])
        XCTAssertTrue(eventually { app.photos.firstMatch.exists && abs(app.photos.firstMatch.frame.minY - top) < 1 })
    }

    /// 큰 제목이 접힌 자리에서 그 높이보다 조금 넘겼다.
    func testComesBackNearTheTopWithItsTitle() throws {
        launch(["-fakePhotos", "300"])
        let first = app.photos.firstMatch
        XCTAssertTrue(first.appears())
        let bar = app.navigationBars.firstMatch
        try app.drag(up: 85)
        XCTAssertTrue(eventually { bar.frame.height < 60 && first.isStill })
        let before = first.frame.minY
        XCTAssertLessThan(before, bar.frame.maxY)
        XCTAssertGreaterThan(before, bar.frame.maxY - 50)

        dieAndComeBack()
        XCTAssertTrue(first.appears())
        XCTAssertTrue(eventually { bar.frame.height < 60 && abs(first.frame.minY - before) < 1 })
    }

    func testComesBackToTheOldestMonthWithItsTitle() {
        launch(["-fakePhotoDays", "0,120"])
        app.buttons["달력"].tap()
        let bar = app.navigationBars.firstMatch
        let oldest = app.buttons.matching(NSPredicate(format: "label ENDSWITH '일, 사진 2장'")).firstMatch
        for _ in 0..<5 where bar.frame.height < 60 { app.swipeDown() }
        XCTAssertTrue(eventually { bar.frame.height > 100 })
        // 큰 제목이 막 접힌 만큼만 넘긴다.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.6))
        from.press(
            forDuration: 0.05, thenDragTo: from.withOffset(CGVector(dx: 0, dy: -130)), withVelocity: .slow, thenHoldForDuration: 0.3)
        XCTAssertTrue(eventually { bar.frame.height < 60 })
        let (label, before) = (oldest.label, oldest.frame)

        dieAndComeBack()
        XCTAssertTrue(app.buttons[label].appears())
        XCTAssertTrue(eventually { bar.frame.height < 60 && abs(app.buttons[label].frame.minY - before.minY) < 2 })
    }

    func testComesBackToTheClusterOnTheMap() {
        launch(["-fakePhotos", "300", "-fakePlaces", "cities"])
        app.buttons["지도"].tap()
        XCTAssertTrue(app.buttons["시작"].appears())
        app.buttons["시작"].tap()
        let pins = app.otherElements["지도"].children(matching: .button)
        XCTAssertTrue(pins.firstMatch.appears())
        pins.firstMatch.tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())

        dieAndComeBack()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
    }

    func testComesBackToTheTagAndTheListItWasOpenedFrom() {
        launch(["-fakePhotos", "300", "-fakeTags", "some"])
        app.buttons["앨범"].tap()
        app.navigationBars.buttons["태그"].tap()
        app.buttons["여행 아래의 태그"].tap()
        app.buttons["여행/교토"].tap()
        XCTAssertTrue(app.navigationBars["여행/교토"].appears())

        dieAndComeBack()
        XCTAssertTrue(app.navigationBars["여행/교토"].appears())
        XCTAssertTrue(eventually { app.photos.count == 9 })
        app.navigationBars.buttons["BackButton"].tap()
        XCTAssertTrue(app.navigationBars["태그"].appears())
        XCTAssertTrue(app.buttons["여행/교토"].appears())
    }

    /// 위쪽 막대 아래에 다 보이는 사진을 위에서부터.
    private func seenPhotos() throws -> [String] {
        let top = app.navigationBars.firstMatch.frame.maxY
        return try app.photoFrames().flatMap { name, frames in frames.map { (name, $0) } }
            .filter { $0.1.minY >= top }.sorted { ($0.1.minY, $0.1.minX) < ($1.1.minY, $1.1.minX) }.map(\.0)
    }

    /// 앱을 뒤로 보낸 다음 끝낸다. 설정에서 권한을 바꾸면 iOS 가 이렇게 한다.
    /// `app.state` 는 앱이 물러난 것을 알기 전에 바뀐다. 그때 끝내면 앱이 자리를 담지 못하므로 담았다는 알림도 본다.
    private func dieAndComeBack(_ changes: [String] = []) {
        var saved: Int32 = 0
        var isSaved: Int32 = 0
        XCTAssertEqual(notify_register_check("com.zerokoo.gallery.places-saved", &saved), UInt32(NOTIFY_STATUS_OK))
        defer { notify_cancel(saved) }
        // 등록한 뒤 처음 보면 알림이 없어도 참이다.
        notify_check(saved, &isSaved)
        XCUIDevice.shared.press(.home)
        XCTAssertTrue(eventually { app.state != .runningForeground })
        XCTAssertTrue(eventually { notify_check(saved, &isSaved) == UInt32(NOTIFY_STATUS_OK) && isSaved != 0 })
        app.terminate()
        app.launchArguments += ["-keepsSettings", "YES"] + changes
        app.launch()
    }

    private func launch(_ arguments: [String]) {
        app.launchArguments = ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-fakePhotoAccess", "full"] + arguments
        app.launch()
    }
}
