import XCTest

@MainActor final class GridTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    override func tearDown() async throws {
        XCUIDevice.shared.orientation = .portrait
    }

    func testEveryPhotoSaysItsDate() {
        launch(photos: 100, language: "en")
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: .now)!
        let date = yesterday.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "en_US")))
        XCTAssertTrue(app.buttons["Photo, \(date)"].firstMatch.exists)
        XCTAssertTrue(app.buttons["Photo, \(date), favorite"].exists)
    }

    func testFastScrollerReachesTheOldestPhoto() throws {
        app.launchArguments = ["-fakeStaysShown", "YES"]
        launch(photos: 2000)
        // 만든 사진은 어제부터 있다.
        let yesterday = Calendar.current.date(byAdding: .day, value: -1, to: .now)!
        let month = yesterday.formatted(Date.FormatStyle(locale: Locale(identifier: "ko_KR")).month(.wide))
        let title = app.navigationBars.firstMatch
        XCTAssertTrue(eventually { title.identifier.hasSuffix(month) })
        let newest = title.identifier
        app.swipeUp(velocity: .slow)
        let window = app.windows.firstMatch.frame
        let handle = app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: window.width - 24, dy: 160))
        handle.press(forDuration: 0.1, thenDragTo: handle.withOffset(CGVector(dx: 0, dy: window.height)))

        XCTAssertNotEqual(app.navigationBars.firstMatch.identifier, newest)
        let menu = app.buttons["사진"].frame.minY
        let end = try app.lowestPhoto()
        XCTAssertLessThanOrEqual(end, menu)
        XCTAssertGreaterThan(end, menu - 40)
    }

    func testPinchingChangesTheColumnsAndKeepsThem() {
        launch(photos: 300)
        func side() -> CGFloat { app.photos.firstMatch.frame.width }
        app.pinch(withScale: 3, velocity: 3)
        let half = (app.frame.width - 64) / 2
        XCTAssertTrue(eventually { abs(side() - half) < 2 })

        app.terminate()
        app.launchArguments += ["-keepsSettings", "YES"]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
        XCTAssertEqual(side(), half, accuracy: 2)

        // 앱 전체에서 오므리면 손가락이 상태 막대와 메뉴 위에서 시작한다.
        app.photos.element(boundBy: 2).pinch(withScale: 0.5, velocity: -1)
        XCTAssertTrue(eventually { side() < half * 0.7 })
    }

    func testNewPhotosDoNotMoveTheOnesBeingSeen() throws {
        launch(photos: 300, access: "partial")
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let seen = app.photos.element(boundBy: 12)
        let (name, frame) = (seen.label, seen.frame)
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].appears())
        let now = try XCTUnwrap(app.photoFrames()[name])
        XCTAssertTrue(now.contains { abs($0.minY - frame.minY) < 1 })
    }

    func testNewPhotosAppearWhenSeeingTheTop() {
        launch(photos: 300, access: "partial")
        // 맨 위에서 열 수를 바꾼 뒤에도 맨 위를 보는 것이다.
        let before = app.photos.firstMatch.frame.width
        app.photos.element(boundBy: 0).pinch(withScale: 0.5, velocity: -1)
        // 바뀌는 도중의 자리를 재지 않게 두 번 이어서 같을 때까지 본다.
        var first = CGRect.zero
        XCTAssertTrue(
            eventually {
                let last = first
                first = app.photos.firstMatch.frame
                return first == last && first.width < before * 0.8
            })
        let top = first.minY
        app.buttons["고른 사진 바꾸기"].tap()

        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].appears())
        XCTAssertTrue(newestPhoto.appears())
        XCTAssertEqual(newestPhoto.frame.minY, top, accuracy: 1)
    }

    func testTurningTheScreenBackShowsTheSamePlace() throws {
        launch(photos: 1000)
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let before = try seenPhotos()
        for _ in 0..<2 {
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
            XCUIDevice.shared.orientation = .portrait
            XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        }
        XCTAssertTrue(eventually { shows(before) })
    }

    func testTurningTheScreenWithAFingerDownKeepsThePlace() throws {
        launch(photos: 1000)
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let first = try seenPhotos()
        var held = first
        let title = app.navigationBars.firstMatch.frame.maxY
        try app.touch(app.fingerKeptDown) { [self] in
            XCTAssertTrue(
                eventually {
                    let last = held
                    held = (try? seenPhotos()) ?? held
                    return held != first && held == last
                })
            XCUIDevice.shared.orientation = .landscapeLeft
            XCTAssertTrue(eventually { app.frame.width > app.frame.height })
        }
        let below = held.compactMap { date, frames in frames.map(\.minY).filter { $0 >= title }.min().map { (date, $0) } }
        let top = try XCTUnwrap(below.min { $0.1 < $1.1 }).0
        XCTAssertTrue(eventually { (try? seenPhotos())?[top] != nil })
        XCUIDevice.shared.orientation = .portrait
        XCTAssertTrue(eventually { app.frame.width < app.frame.height })
        XCTAssertTrue(eventually { shows(held) })
    }

    func testDraggingTheCornerOfTheWindowKeepsThePlace() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        launch(photos: 1000)
        try app.fillTheScreen()
        let screen = app.window.frame
        let small = CGPoint(x: screen.maxX - 400, y: screen.maxY - 330)
        let large = CGPoint(x: screen.maxX - 10, y: screen.maxY - 90)
        try app.dragCorner(through: [large])
        app.swipeUp(velocity: .slow)
        let before = try seenPhotos()
        try app.dragCorner(through: [small, large, small, large])
        XCTAssertTrue(eventually { shows(before) })
        try app.fillTheScreen()
    }

    func testTappingTheStatusBarShowsTheTopAndThenNewPhotos() throws {
        launch(photos: 300, access: "partial")
        let top = try seenPhotos()
        let topRow = app.photos.firstMatch.frame.minY
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        XCTAssertFalse(shows(top))
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: 60, dy: 15)).tap()
        XCTAssertTrue(eventually { shows(top) })

        app.buttons["고른 사진 바꾸기"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 303장 ·"].appears())
        XCTAssertTrue(newestPhoto.appears())
        XCTAssertEqual(newestPhoto.frame.minY, topRow, accuracy: 1)
    }

    func testWideningTheWindowToFitEveryPhotoKeepsThePlace() throws {
        // 격자의 끝에 닿지 않게 넘긴다.
        try widenAndShrinkTheWindow(afterDragging: 130)
    }

    func testWideningTheWindowToFitEveryPhotoKeepsThePlaceNearTheTop() throws {
        try widenAndShrinkTheWindow(afterDragging: 90)
    }

    /// 사진이 다 들어가게 창을 키웠다 되돌린다. [height] 는 큰 제목이 접힐 만큼이다.
    private func widenAndShrinkTheWindow(afterDragging height: CGFloat) throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .pad)
        launch(photos: 17)
        try app.fillTheScreen()
        let screen = app.window.frame
        try app.dragCorner(through: [CGPoint(x: screen.maxX - 60, y: screen.maxY - 330)])
        let window = app.window.frame
        let bar = app.navigationBars.firstMatch
        let top = try seenPhotos()
        try app.drag(up: height)
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill })
        XCTAssertFalse(shows(top))
        XCTAssertLessThan(bar.frame.height, 60)
        let before = try seenPhotos()

        try app.dragCorner(through: [CGPoint(x: screen.maxX - 10, y: screen.maxY - 90)])
        XCTAssertTrue(eventually { app.showsEveryPhoto(of: 17) })
        // 처음에 잡은 모서리의 자리로 돌아간다.
        try app.dragCorner(through: [CGPoint(x: window.maxX - 4, y: window.maxY - 4)])
        XCTAssertTrue(eventually { shows(before) && bar.frame.height < 60 })
        try app.fillTheScreen()
    }

    /// 세로에서는 사진이 다 들어가고 가로에서는 넘친다.
    func testTurningToFitEveryPhotoKeepsThePlaceUntilNewPhotosCome() throws {
        try XCTSkipUnless(UIDevice.current.userInterfaceIdiom == .phone)
        launch(photos: 15, access: "partial")
        turn(.landscapeLeft)
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill })
        let top = try seenPhotos()
        app.dragUp()
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill })
        XCTAssertFalse(shows(top))
        let before = try seenPhotos()
        turn(.portrait)
        XCTAssertTrue(eventually { app.showsEveryPhoto(of: 15) })
        turn(.landscapeLeft)
        XCTAssertTrue(eventually { shows(before) })

        turn(.portrait)
        app.buttons["고른 사진 바꾸기"].tap()
        XCTAssertTrue(app.staticTexts["고른 사진 18장 ·"].appears())
        turn(.landscapeLeft)
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill && newestPhoto.isHittable })
    }

    func testTurningTheScreenWhileDraggingToSelectKeepsThePlace() throws {
        launch(photos: 1000)
        app.swipeUp(velocity: .slow)
        app.swipeUp(velocity: .slow)
        let seen = try seenPhotos()
        let middle = CGPoint(x: app.window.frame.midX, y: app.window.frame.midY + 40)
        let photo = try XCTUnwrap(seen.values.joined().min { abs($0.midY - middle.y) < abs($1.midY - middle.y) })
        // 세로에서는 가운데지만 가로에서는 화면의 끝인 높이다.
        let from = CGPoint(x: photo.midX, y: photo.midY)
        let to = CGPoint(x: from.x, y: from.y + 90)
        let side = CGPoint(x: to.x + 120, y: to.y)
        let title = app.navigationBars.firstMatch
        var chosen = ""
        try app.touch([[(0, from), (1, from), (1.5, to), (8, to), (9, side), (9.5, side)]]) { [self] in
            // 끄는 동안 늘던 것이 멈출 때까지 본다.
            XCTAssertTrue(
                eventually {
                    let last = chosen
                    chosen = title.identifier
                    return chosen == last && chosen.hasSuffix("장 고름") && chosen != "1장 고름"
                })
            turn(.landscapeLeft)
        }
        turn(.portrait)
        XCTAssertTrue(eventually { shows(seen) })
        XCTAssertEqual(title.identifier, chosen)
    }

    func testTurningTheScreenWhileViewingAPhotoClosesOntoItsCell() throws {
        launchPairs()
        let name = try openLowestPhoto()
        turn(.landscapeLeft)
        close()
        let (title, menu) = (app.navigationBars.firstMatch.frame.maxY, app.buttons["사진"].frame.minY)
        XCTAssertTrue(eventually { (try? app.photoFrames())?[name]?.contains { $0.minY >= title && $0.maxY <= menu } == true })
    }

    func testTurningTheScreenBackWhileViewingAPhotoKeepsThePlace() throws {
        launchPairs()
        try openLowestPhoto()
        turn(.landscapeLeft)
        turn(.portrait)
        close()
        // 시스템이 돌리는 동안 큰 제목을 접기도 한다.
        let (first, bar) = (app.photos.firstMatch, app.navigationBars.firstMatch)
        XCTAssertTrue(eventually { first.exists && abs(first.frame.minY - bar.frame.maxY) < 1 })

        app.swipeUp(velocity: .slow)
        XCTAssertTrue(eventually { first.isStill })
        let seen = try seenPhotos()
        try openLowestPhoto()
        turn(.landscapeLeft)
        turn(.portrait)
        close()
        XCTAssertTrue(eventually { shows(seen) })
    }

    /// 하루에 두 장씩 넣는다. 둘은 같은 줄에 놓여, 날짜가 맞으면 연 사진의 줄이다.
    private func launchPairs() {
        app.launchArguments = ["-fakePhotoDays", (1...60).map(String.init).joined(separator: ",")]
        launch(photos: 0)
    }

    /// 메뉴 위에 다 보이는 사진 가운데 맨 아래의 것을 연다. 메뉴에 닿을 만큼 가까운 칸은 열 때 가운데로 넘어가므로 뺀다.
    @discardableResult private func openLowestPhoto() throws -> String {
        XCTAssertTrue(eventually { app.photos.firstMatch.isStill })
        let menu = app.buttons["사진"].frame.minY - 30
        let seen = try seenPhotos().flatMap { name, frames in frames.map { (name, $0) } }
        let (name, frame) = try XCTUnwrap(seen.filter { $0.1.maxY < menu }.max { $0.1.maxY < $1.1.maxY })
        app.coordinate(withNormalizedOffset: .zero).withOffset(CGVector(dx: frame.midX, dy: frame.midY)).tap()
        XCTAssertTrue(app.buttons["정보"].appears())
        return name
    }

    private func close() {
        app.buttons["뒤로"].firstMatch.tap()
        XCTAssertTrue(app.buttons["정보"].disappears())
    }

    private func turn(_ orientation: UIDeviceOrientation) {
        XCUIDevice.shared.orientation = orientation
        XCTAssertTrue(eventually { (app.frame.width > app.frame.height) == orientation.isLandscape })
    }

    /// 「고른 사진 바꾸기」로 더한 오늘의 사진.
    private var newestPhoto: XCUIElement {
        let today = Date.now.formatted(Date.FormatStyle(date: .long, time: .omitted, locale: Locale(identifier: "ko_KR")))
        return app.photos.matching(NSPredicate(format: "label BEGINSWITH %@", today)).firstMatch
    }

    /// 화면에 다 보이는 사진. 화면 밖에 미리 놓인 칸은 1pt 가 안 되게 어긋나도 달라질 수 있다.
    private func seenPhotos() throws -> [String: [CGRect]] {
        // 사진의 자리는 창의 왼쪽 위에서 잰다.
        let screen = CGRect(origin: .zero, size: app.window.frame.size)
        let seen = try app.photoFrames().mapValues { $0.filter(screen.contains) }.filter { !$0.value.isEmpty }
        XCTAssertFalse(seen.isEmpty)
        return seen
    }

    private func shows(_ photos: [String: [CGRect]]) -> Bool {
        guard let now = try? app.photoFrames() else { return false }
        return photos.allSatisfy { date, frames in
            frames.allSatisfy { frame in
                now[date, default: []].contains { abs($0.minY - frame.minY) < 1 && $0.minX == frame.minX }
            }
        }
    }

    private func launch(photos: Int, language: String = "ko", access: String = "full") {
        app.launchArguments += [
            "-AppleLanguages", "(\(language))", "-AppleLocale", language == "ko" ? "ko_KR" : "en_US",
            "-fakePhotoAccess", access, "-fakePhotos", "\(photos)",
        ]
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}

extension XCUIApplication {
    /// 격자의 사진. 다른 단추도 있어 읽는 글로 가린다.
    var photos: XCUIElementQuery { buttons.matching(Self.isPhoto) }

    private static var isPhoto: NSPredicate {
        NSPredicate(format: "label CONTAINS '일 사진' OR label BEGINSWITH 'Photo, ' OR label BEGINSWITH 'Foto, '")
    }

    /// 놓인 사진의 자리. 화면을 한 번에 읽는다. 사진마다 물으면 느린 기기에서 화면 하나에 십여 초가 걸린다.
    func photoFrames() throws -> [String: [CGRect]] {
        func images(_ element: any XCUIElementSnapshot) -> [any XCUIElementSnapshot] {
            (element.elementType == .button ? [element] : []) + element.children.flatMap(images)
        }
        let photos = try images(snapshot()).filter { Self.isPhoto.evaluate(with: ["label": $0.label]) }
        return Dictionary(grouping: photos, by: \.label).mapValues { $0.map(\.frame) }
    }

    /// 가로 화면에서도 격자를 넘긴다. `swipeUp()` 은 사진이 적은 가로 화면에서 격자를 넘기지 못한다.
    func dragUp() {
        let from = coordinate(withNormalizedOffset: CGVector(dx: 0.7, dy: 0.7))
        from.press(
            forDuration: 0.05, thenDragTo: from.withOffset(CGVector(dx: 0, dy: -150)), withVelocity: .slow, thenHoldForDuration: 0.3)
    }

    /// 위쪽 막대와 메뉴 사이에 사진이 모두 보인다.
    func showsEveryPhoto(of count: Int) -> Bool {
        let (top, bottom) = (navigationBars.firstMatch.frame.maxY, buttons["사진"].frame.minY)
        let frames = (try? photoFrames())?.values.joined()
        return frames?.filter { $0.minY >= top - 1 && $0.maxY <= bottom }.count == count
    }

    func lowestPhoto() throws -> CGFloat {
        try photoFrames().values.joined().map(\.maxY).max() ?? 0
    }
}
