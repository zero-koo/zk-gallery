import XCTest

@MainActor final class CalendarTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    override func tearDown() async throws {
        XCUIDevice.shared.orientation = .portrait
    }

    func testADayOpensItsPhotosAndTheViewerStaysInThem() {
        launch(["-fakePhotoDays", "0,1,2"])
        day(0).tap()
        XCTAssertTrue(app.navigationBars[name(of: 0)].appears())
        XCTAssertEqual(app.photos.count, 2)

        app.photos.element(boundBy: 1).tap()
        XCTAssertTrue(app.buttons["지우기"].appears())
        // 그날의 마지막 사진이라 더 넘어가지 않는다. 지우면 앞의 사진이 나온다.
        app.swipeLeft()
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.otherElements["앞뒤 사진"].disappears())
        XCTAssertTrue(app.buttons["정보"].exists)
        app.buttons["지우기"].tap()

        XCTAssertTrue(app.staticTexts["이제 사진이 없어요"].appears())
        app.buttons["뒤로"].tap()
        XCTAssertTrue(app.descendants(matching: .any)["\(spokenName(of: 0)), 사진 없음"].firstMatch.appears())
        XCTAssertTrue(day(1).exists)
        XCTAssertTrue(day(2).exists)
    }

    func testAPhotoTappedWhileGoingBackDoesNotOpen() throws {
        launch(["-fakePhotoDays", "0", "-fakeStall", "0.1"])
        day(0).tap()
        let back = app.navigationBars.buttons["BackButton"]
        XCTAssertTrue(eventually { back.isHittable })

        try app.tapTogether(back, app.photos.element(boundBy: 1))
        XCTAssertTrue(back.disappears())
        XCTAssertTrue(eventually { day(0).isHittable })
        XCTAssertFalse(app.buttons["정보"].exists)
    }

    func testAPhotoTappedWhileLeavingByTheMenuDoesNotOpen() throws {
        launch(["-fakePhotoDays", "0", "-fakeStall", "0.1"])
        day(0).tap()
        let back = app.navigationBars.buttons["BackButton"]
        XCTAssertTrue(eventually { back.isHittable })

        try app.tapTogether(app.buttons["달력"], app.photos.element(boundBy: 1))
        XCTAssertTrue(back.disappears())
        XCTAssertTrue(eventually { day(0).isHittable })
        XCTAssertFalse(app.buttons["정보"].exists)
    }

    func testSelectsAndDeletesPhotosOfTheDay() {
        launch(["-fakePhotoDays", "0,1,2"])
        day(0).tap()
        XCTAssertTrue(app.navigationBars[name(of: 0)].appears())
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.element(boundBy: 0).tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        // 고르는 동안에는 쓸어도 달력으로 돌아가지 않는다.
        let edge = app.coordinate(withNormalizedOffset: CGVector(dx: 0, dy: 0.5))
        edge.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)))
        app.swipeRight()
        XCTAssertTrue(app.navigationBars["1장 고름"].exists)
        app.buttons["지우기"].tap()
        XCTAssertTrue(app.navigationBars[name(of: 0)].appears())
        XCTAssertTrue(eventually { app.photos.count == 1 })
    }

    func testFastScrollerReachesTheOldestMonth() {
        launch(["-fakePhotoDays", "0,4000", "-fakeStaysShown", "YES"])
        // 가장 최근 달의 말일까지 메뉴 위에 있다.
        assertEndsAboveTheMenu()
        app.swipeDown(velocity: .slow)
        let window = app.windows.firstMatch.frame
        let handle = app.coordinate(withNormalizedOffset: .zero)
            .withOffset(CGVector(dx: window.width - 24, dy: app.buttons["사진"].frame.minY - 50))
        handle.press(forDuration: 0.1, thenDragTo: handle.withOffset(CGVector(dx: 0, dy: -window.height)))

        XCTAssertTrue(day(4000).appears())
        let month = date(4000).formatted(.dateTime.month(.wide).locale(korean))
        XCTAssertTrue(app.navigationBars[month].appears())

        // 여기서 isHittable 은 눌리는 날에도 거짓이라 자리를 누른다.
        let oldest = day(4000).frame
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: oldest.midX, dy: oldest.midY)).tap()
        XCTAssertTrue(app.navigationBars[name(of: 4000)].appears())
    }

    func testPassedDaysAreHiddenButTheTitleIsNot() throws {
        launch(["-fakePhotos", "300"])
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.4))
        let bar = app.navigationBars.firstMatch.frame
        // 접힌 제목은 가운데에 있어 토요일 칸에 닿지 않는다.
        let aboveSaturdays = CGRect(x: bar.maxX - 40, y: bar.minY, width: 1, height: bar.height)
        // 칸 하나를 다 넘기는 동안 본다. 한 번만 보면 칸 사이의 빈틈이 걸릴 수 있다.
        for _ in 0..<4 {
            from.press(
                forDuration: 0.05, thenDragTo: from.withOffset(CGVector(dx: 0, dy: 25)), withVelocity: .slow, thenHoldForDuration: 0.2)
            XCTAssertTrue(try isPlain(aboveSaturdays))
        }
        for _ in 0..<3 { app.swipeDown(velocity: .fast) }
        // 제목이 펴지면 막대가 길어지고, 접힌 동안 요일 줄이 있던 곳에 제목이 놓인다.
        XCTAssertTrue(eventually { app.navigationBars.firstMatch.frame.height > bar.height + 40 })
        XCTAssertFalse(try isPlain(CGRect(x: 16, y: bar.maxY, width: 60, height: 50)))
    }

    func testAShortCalendarOpensAtItsEndWithTheTitle() {
        // 두 달이 열 주를 넘지 않아야 끝까지 넘길 거리가 큰 제목이 접히는 높이보다 짧다.
        let (days, other) = twoMonths(weeks: 10) ?? lastMonth
        launch(["-fakePhotoDays", "0,\(days)"])

        let bar = app.navigationBars.firstMatch
        XCTAssertTrue(eventually { bar.frame.height < 60 })
        let title = CGRect(x: bar.frame.midX - 20, y: bar.frame.minY, width: 40, height: bar.frame.height)
        XCTAssertTrue(eventually { (try? isPlain(title)) == false })
        let last = lastDay(of: max(other, .now))
        XCTAssertTrue(eventually { last.exists && last.frame.maxY <= app.buttons["사진"].frame.minY })
    }

    func testReadsTheMonthTheDayAndToday() {
        // 가장 오래된 달에는 머리글이 없다.
        launch(["-fakePhotoDays", "0,40,80"])
        XCTAssertEqual(day(0).value as? String, "오늘")
        let empty = app.descendants(matching: .any)["\(spokenName(of: 41)), 사진 없음"].firstMatch
        for _ in 0..<3 where !empty.exists { app.swipeDown(velocity: .slow) }
        XCTAssertTrue(empty.exists)
        XCTAssertTrue(day(40).exists)
        let month = Calendar.current.date(byAdding: .day, value: -40, to: .now)!.formatted(.dateTime.month(.wide).locale(korean))
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@ AND label ENDSWITH '2장'", month)).firstMatch.exists)
    }

    func testTheDayIsKeptWhileSeeingAnotherTab() {
        launch(["-fakePhotoDays", "0,1,2"])
        day(0).tap()
        XCTAssertTrue(app.navigationBars[name(of: 0)].appears())
        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
        app.buttons["달력"].firstMatch.tap()
        XCTAssertTrue(app.navigationBars[name(of: 0)].appears())
    }

    func testTurningTheScreenBackShowsTheSameWeek() {
        launch(["-fakePhotos", "2000"])
        app.swipeDown(velocity: .slow)
        app.swipeDown(velocity: .slow)
        let days = app.buttons.matching(NSPredicate(format: "label CONTAINS '일, 사진'"))
        let seen = days.element(boundBy: days.count / 2)
        let (label, before) = (seen.label, seen.frame)
        for _ in 0..<2 {
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
            XCUIDevice.shared.orientation = .portrait
            XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        }
        XCTAssertTrue(eventually { app.buttons[label].exists && abs(app.buttons[label].frame.minY - before.minY) < 1 })
    }

    func testTurningTheScreenBackShowsTheEndAgain() {
        launch(["-fakePhotos", "2000"])
        assertEndsAboveTheMenu()
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        XCUIDevice.shared.orientation = .portrait
        XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        assertEndsAboveTheMenu()
    }

    func testAFoldedTitleKeepsTheEndWhenTheScreenTurns() throws {
        // 제목을 펴면 넘치고 접으면 다 들어가야 한다.
        guard let (days, other) = twoMonths(weeks: 10) else { throw XCTSkip("이번 달과 더해 열 주가 되는 달이 없다") }
        launch(["-fakePhotoDays", "0,\(days)"])
        let bar = app.navigationBars.firstMatch
        XCTAssertTrue(eventually { bar.frame.height < 60 })
        // 제목이 겨우 접힐 만큼만 끈다. 더 끌면 달력이 되튕기며 자리를 다시 잡는다.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        for distance in stride(from: 74.0, through: 90, by: 2) {
            app.swipeDown(velocity: .slow)
            XCTAssertTrue(eventually { bar.frame.height > 90 })
            from.press(
                forDuration: 0.05, thenDragTo: from.withOffset(CGVector(dx: 0, dy: -distance)), withVelocity: .slow,
                thenHoldForDuration: 0.3)
            if bar.frame.height < 60 { break }
        }
        XCTAssertTrue(eventually { bar.frame.height < 60 })

        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        assertEndsAboveTheMenu(with: max(other, .now))
    }

    func testTurningTheScreenWhileItBouncesKeepsTheEnd() throws {
        launch(["-fakePhotos", "2000"])
        assertEndsAboveTheMenu()
        try flingPastTheEnd()
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        assertEndsAboveTheMenu()
    }

    func testTurningTheScreenWithAFingerDownKeepsTheWeek() throws {
        launch(["-fakePhotos", "2000"])
        app.swipeDown(velocity: .slow)
        app.swipeDown(velocity: .slow)
        let days = app.buttons.matching(NSPredicate(format: "label CONTAINS '일, 사진'"))
        let weekdays = app.navigationBars.firstMatch.frame.maxY + 40
        let seen = try XCTUnwrap(days.allElementsBoundByIndex.first { $0.frame.minY > weekdays })
        XCTAssertTrue(eventually { seen.isStill })
        let day = app.buttons[seen.label]
        var held = day.frame
        try app.touch(app.fingerKeptDown) { [self] in
            XCTAssertTrue(eventually { day.frame.minY > held.minY + 30 && day.isStill })
            held = day.frame
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        }
        XCTAssertTrue(eventually { day.exists && app.window.frame.contains(day.frame) && day.isStill })
        XCUIDevice.shared.orientation = .portrait
        XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        XCTAssertTrue(eventually { day.exists && abs(day.frame.minY - held.minY) < 1 })
    }

    func testShrinkingTheWindowWhileItBouncesLeavesNoGap() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        guard let (days, other) = twoMonths(weeks: 11) else { throw XCTSkip("이번 달과 더해 열한 주가 되는 달이 없다") }
        // 열한 주는 꽉 찬 창(11인치)에 조금 넘치고, 줄인 창에서는 꽉 찬 창보다 짧다.
        launch(["-fakePhotoDays", "0,\(days)"])
        try app.fillTheScreen()
        try app.dragCorner(through: [CGPoint(x: 400, y: 600)])
        XCTAssertTrue(app.window.frame.width < 500 && app.window.frame.height < 700)
        try app.fillTheScreen()

        // 튕긴 뒤에 창을 읽으면 그 사이에 멈춘다.
        let bar = app.emptyBar
        try flingPastTheEnd()
        try app.doubleTap(bar)
        XCTAssertTrue(eventually { app.window.frame.width < 500 })
        assertEndsAboveTheMenu(with: max(other, .now))
        try app.fillTheScreen()
    }

    func testDraggingTheCornerOfTheWindowKeepsTheEnd() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        launch(["-fakePhotoDays", "0,\(lastMonth.days)"])
        try app.fillTheScreen()
        let screen = app.window.frame
        let small = CGPoint(x: screen.maxX - 400, y: screen.maxY - 330)
        let large = CGPoint(x: screen.maxX - 10, y: screen.maxY - 90)
        try app.dragCorner(through: [small, large, small, large, small, large, small])
        XCTAssertLessThan(app.window.frame.width, screen.width - 200)
        assertEndsAboveTheMenu()
        try app.fillTheScreen()
    }

    func testIsUsableWithTheLargestText() throws {
        launch(
            ["-fakePhotos", "300", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"], language: "en")
        try app.audit()
    }

    func testTappingTheStatusBarShowsTheTop() {
        launch(["-fakePhotoDays", "0,200"])
        let bar = app.navigationBars.firstMatch
        // 아이패드에서는 더 여러 번 쓸어야 맨 위다.
        for _ in 0..<8 where bar.frame.height < 90 { app.swipeDown(velocity: .fast) }
        let first = day(200)
        XCTAssertTrue(eventually { first.exists && bar.frame.height > 90 && first.isStill })
        let top = first.frame
        for _ in 0..<2 { app.swipeUp(velocity: .fast) }
        XCTAssertTrue(eventually { bar.frame.height < 60 })
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: 60, dy: 15)).tap()
        XCTAssertTrue(eventually { first.exists && abs(first.frame.minY - top.minY) < 1 })
    }

    /// 사진을 한 장 더 넣을 날. 며칠 전인지와 그 날짜다.
    private typealias OtherDay = (days: Int, date: Date)

    private var lastMonth: OtherDay { otherDay(inMonths: -1) }

    private func otherDay(inMonths months: Int) -> OtherDay {
        let calendar = Calendar(identifier: .gregorian)
        let date = calendar.date(byAdding: .month, value: months, to: .now)!
        return (calendar.dateComponents([.day], from: calendar.startOfDay(for: date), to: calendar.startOfDay(for: .now)).day!, date)
    }

    /// 이번 달과 그날의 달만 있으면 [count] 주인 달력이 된다. 그런 달이 없으면 nil 이다.
    private func twoMonths(weeks count: Int) -> OtherDay? {
        var calendar = Calendar(identifier: .gregorian)
        calendar.firstWeekday = 1
        func weeks(_ month: Date) -> Int { calendar.range(of: .weekOfMonth, in: .month, for: month)!.count }
        return ([-1] + Array(1...11)).map(otherDay).first { weeks($0.date) + weeks(.now) == count }
    }

    /// 끝에서 위로 튕긴다. 되튕기는 동안 돌아온다. 대자마자 움직이면 시뮬레이터가 손짓을 거의 다 잃는다.
    private func flingPastTheEnd() throws {
        let from = CGPoint(x: app.windows.firstMatch.frame.midX, y: app.windows.firstMatch.frame.midY + 100)
        try app.touch([[(0, from), (0.05, from), (0.17, CGPoint(x: from.x, y: from.y - 400))]])
    }

    /// 화면의 그 자리가 한 가지 색인지.
    private func isPlain(_ place: CGRect) throws -> Bool {
        let image = try XCTUnwrap(XCUIScreen.main.screenshot().image.cgImage)
        let scale = CGFloat(image.width) / app.frame.width
        let spot = try XCTUnwrap(image.cropping(to: place.applying(.init(scaleX: scale, y: scale))))
        var pixels = [UInt8](repeating: 0, count: spot.width * spot.height * 4)
        let context = CGContext(
            data: &pixels, width: spot.width, height: spot.height, bitsPerComponent: 8, bytesPerRow: spot.width * 4,
            space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue)
        try XCTUnwrap(context).draw(spot, in: CGRect(x: 0, y: 0, width: spot.width, height: spot.height))
        return pixels.indices.allSatisfy { abs(Int(pixels[$0]) - Int(pixels[$0 % 4])) <= 3 }
    }

    /// 이번 달이나 [month] 의 말일이 메뉴 바로 위에 있다.
    private func assertEndsAboveTheMenu(with month: Date = .now) {
        let lastDay = lastDay(of: month)
        XCTAssertTrue(
            eventually {
                guard lastDay.exists, lastDay.isStill else { return false }
                let gap = app.buttons["사진"].frame.minY - lastDay.frame.maxY
                return gap >= 0 && gap < 40
            })
    }

    /// 그 달의 말일.
    private func lastDay(of month: Date) -> XCUIElement {
        let end = Calendar.current.dateInterval(of: .month, for: month)!.end.addingTimeInterval(-1)
        let name = end.formatted(Date.FormatStyle(date: .complete, locale: korean))
        return app.descendants(matching: .any).matching(NSPredicate(format: "label BEGINSWITH %@", name)).firstMatch
    }

    private let korean = Locale(identifier: "ko_KR")

    private func launch(_ arguments: [String], language: String = "ko") {
        app.launchArguments =
            ["-AppleLanguages", "(\(language))", "-AppleLocale", language == "ko" ? "ko_KR" : "en_US", "-fakePhotoAccess", "full"]
            + arguments
        app.launch()
        app.buttons[language == "ko" ? "달력" : "Calendar"].tap()
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label CONTAINS ', '")).firstMatch.appears())
    }

    /// 사진이 있는 날. [ago] 는 며칠 전인지다.
    private func day(_ ago: Int) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "\(spokenName(of: ago)), 사진 ")).firstMatch
    }

    private func spokenName(of ago: Int) -> String { date(ago).formatted(Date.FormatStyle(date: .complete, locale: korean)) }

    private func name(of ago: Int) -> String { date(ago).formatted(Date.FormatStyle(date: .long, locale: korean)) }

    private func date(_ ago: Int) -> Date { Calendar.current.date(byAdding: .day, value: -ago, to: .now)! }
}
