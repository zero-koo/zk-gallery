import XCTest

/// 지도의 그림은 받지 못해도 된다. 핀은 앱이 그린다.
@MainActor final class MapTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    override func tearDown() async throws {
        XCUIDevice.shared.orientation = .portrait
    }

    func testPinsMergeAndSplitWithTheZoom() {
        openMap()
        XCTAssertTrue(app.staticTexts["지도, 사진 60장"].appears())
        XCTAssertTrue(eventually { pinCounts() == [7, 7, 8, 8, 30] })

        // 지도 전체에서 오므리면 손가락이 메뉴 위에서 시작한다.
        pin(30).pinch(withScale: 0.2, velocity: -2)
        XCTAssertTrue(eventually { pinCounts() == [60] })

        // 핀이 화면 끝에 있으면 손가락의 자리가 잘려, 벌릴수록 핀이 화면 밖으로 밀려난다. 가운데쯤으로 옮기고 벌린다.
        var last = CGRect.null
        XCTAssertTrue(
            eventually {
                defer { last = pin(60).frame }
                return pin(60).frame == last
            }, "지도가 멈추지 않는다")
        let beside = pin(60).coordinate(withNormalizedOffset: CGVector(dx: 2, dy: 2))
        let toCenter = CGVector(dx: app.frame.midX - pin(60).frame.midX, dy: 0)
        beside.press(forDuration: 0.1, thenDragTo: beside.withOffset(toCenter), withVelocity: .slow, thenHoldForDuration: 0.3)
        XCTAssertTrue(eventually { pin(60).exists && abs(pin(60).frame.midX - app.frame.midX) < 100 })
        XCTAssertTrue(
            eventually {
                let counts = pinCounts()
                if counts == [60] { pin(60).pinch(withScale: 3, velocity: 3) }
                return !counts.isEmpty && counts != [60]
            })
    }

    /// 애플 지도는 온 세계가 보일 만큼 줄지 않는다.
    func testStartsAtTheMostPhotographedPlaceWhenTheWorldDoesNotFit() {
        openMap(places: "everywhere")
        XCTAssertTrue(
            eventually {
                guard let most = pinCounts().last, most >= 15 else { return false }
                // 화면 밖에도 장수가 같은 핀이 있다.
                return pins.matching(identifier: "이곳에서 찍은 사진 \(most)장").allElementsBoundByIndex
                    .contains { abs($0.frame.midX - app.frame.midX) < 2 }
            })
    }

    func testAPinOpensItsPhotosAndNothingElse() {
        openMap()
        XCTAssertTrue(pin(30).appears())
        pin(30).tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
        XCTAssertTrue(app.buttons["더보기"].disappears())
        XCTAssertTrue(app.buttons["애플 지도에서 열기"].exists)
        // 묶음이 그대로 있고, 판 위의 남은 자리의 가운데에 온다.
        XCTAssertTrue(eventually { pin(30).exists && pin(30).isSelected && abs(pin(30).frame.midX - app.frame.midX) < 2 })
        XCTAssertTrue(pin(8).exists)
        let chosen = pin(30).frame

        app.photos.firstMatch.tap()
        XCTAssertTrue(app.buttons["정보"].appears())
        app.buttons["뒤로"].firstMatch.tap()

        XCTAssertTrue(eventually { app.buttons["사진 모두 보기"].isHittable })
        app.buttons["사진 모두 보기"].tap()
        XCTAssertTrue(app.navigationBars["이곳에서 찍은 사진"].appears())
        XCTAssertTrue(app.buttons["더보기"].appears())
        // 여기서도 고를 수 있고, 고르는 동안에는 뒤로 가지 않는다.
        app.navigationBars.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        XCTAssertFalse(app.navigationBars.buttons["BackButton"].exists)
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        XCTAssertTrue(app.buttons["지우기"].appears())
        app.navigationBars.buttons["고르기 끝내기"].tap()
        XCTAssertTrue(app.navigationBars["이곳에서 찍은 사진"].appears())
        app.navigationBars.buttons["BackButton"].tap()

        // 판은 돌아와도 열려 있고, 지도의 빈 곳을 누르면 닫힌다.
        XCTAssertTrue(eventually { app.buttons["사진 모두 보기"].isHittable })
        map.coordinate(withNormalizedOffset: CGVector(dx: 0.95, dy: 0.25)).tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].disappears())
        XCTAssertTrue(app.buttons["더보기"].appears())
        // 닫아도 보던 곳은 움직이지 않는다.
        XCTAssertTrue(eventually { !pin(30).isSelected && abs(pin(30).frame.maxY - chosen.maxY) < 2 })
    }

    /// 큰 핀이 골라지면 커지며 누른 핀을 덮어, 누른 핀이 사라진 것처럼 보인다.
    func testASmallPinBehindABigOneIsPickedWhereItShows() {
        openMap(places: "close")
        XCTAssertTrue(eventually { pinCounts() == [5, 55] })
        pin(5).coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.25)).tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
        XCTAssertTrue(eventually { pin(5).isSelected && !pin(55).isSelected })
    }

    func testAPhotoTappedWhileGoingBackDoesNotOpen() throws {
        openMap(arguments: ["-fakeStall", "0.1"])
        XCTAssertTrue(pin(30).appears())
        pin(30).tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
        app.buttons["사진 모두 보기"].tap()
        let back = app.navigationBars.buttons["BackButton"]
        XCTAssertTrue(eventually { back.isHittable })

        try app.tapTogether(back, app.photos.element(boundBy: 1))
        XCTAssertTrue(back.disappears())
        XCTAssertTrue(eventually { app.buttons["사진 모두 보기"].isHittable })
        XCTAssertFalse(app.buttons["정보"].exists)
    }

    func testThePanelStandsBesideTheMapWhenWide() {
        openMap()
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        // 낮은 화면에서는 모두 보이게 줄어 한 묶음이 된다.
        XCTAssertTrue(pin(60).appears())
        pin(60).tap()
        XCTAssertTrue(app.buttons["사진 모두 보기"].appears())
        XCTAssertTrue(eventually { app.buttons["더보기"].isHittable })
        XCTAssertLessThan(app.buttons["더보기"].frame.maxX, app.buttons["사진 모두 보기"].frame.minX)
    }

    func testSaysWhenThereAreNoPlaces() {
        openMap(places: "none")
        XCTAssertTrue(app.staticTexts["찍은 곳이 적힌 사진이 없어요"].appears())
        XCTAssertFalse(map.exists)
    }

    func testSaysWhenTheMapDoesNotCome() {
        openMap(arguments: ["-fakeMapOffline", "YES"])
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH '지도를 받지 못했어요'")).firstMatch.appears())
        XCTAssertTrue(pin(30).isHittable)
    }

    func testIsUsableWithTheLargestText() throws {
        openMap(
            language: "en",
            arguments: ["-fakeMapOffline", "YES", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH 'The map couldn’t'")).firstMatch.appears())
        try audit()
        // 알림이 위쪽의 핀을 덮고 있다.
        app.otherElements["Map"].children(matching: .button)["8 photos taken here"].firstMatch.tap()
        XCTAssertTrue(app.buttons["See all photos"].appears())
        try audit()
    }

    /// 애플의 「법적 정보」는 우리가 키울 수 없다.
    private func audit() throws {
        try app.audit { $0.elementType == .link }
    }

    private var map: XCUIElement { app.maps.firstMatch }

    /// 핀은 지도의 바로 아래와 `AnnotationContainer` 의 안에 두 번 나온다. 안의 것은 지도가 멈춘 뒤에도 빠져 있을 때가 있다.
    /// 바로 아래에는 화면 밖에 미리 놓인 핀도 있다.
    private var pins: XCUIElementQuery {
        app.otherElements["지도"].children(matching: .button)
            .matching(NSPredicate(format: "label MATCHES '이곳에서 찍은 사진 [0-9]+장'"))
    }

    private func pin(_ count: Int) -> XCUIElement { pins["이곳에서 찍은 사진 \(count)장"].firstMatch }

    /// 한 번에 읽는다. 하나씩 다시 찾으면 지도가 움직이는 동안 핀이 줄어 없는 핀을 찾다가 실패한다.
    private func pinCounts() -> [Int] {
        guard let map = try? app.otherElements["지도"].snapshot() else { return [] }
        return map.children.filter { $0.elementType == .button && $0.label.wholeMatch(of: /이곳에서 찍은 사진 [0-9]+장/) != nil }
            .compactMap { Int($0.label.filter(\.isNumber)) }.sorted()
    }

    private func openMap(places: String = "cities", language: String = "ko", arguments: [String] = []) {
        app.launchArguments =
            [
                "-AppleLanguages", "(\(language))", "-AppleLocale", language == "ko" ? "ko_KR" : "en_US",
                "-fakePhotoAccess", "full", "-fakePhotos", "60", "-fakePlaces", places,
            ] + arguments
        app.launch()
        app.buttons[language == "ko" ? "지도" : "Map"].tap()
        app.buttons[language == "ko" ? "시작" : "Start"].tap()
    }
}
