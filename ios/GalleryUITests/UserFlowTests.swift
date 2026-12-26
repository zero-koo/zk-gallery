import Photos
import XCTest

/// 사용자가 하는 일을 기기의 실제 사진과 시스템의 창으로 처음부터 끝까지 따라간다. 갈래와 경계는 가짜 사진을 쓰는 다른 테스트가 본다.
/// 사진은 오늘, 어제, 그제의 한 장씩이고 날짜로 알아본다. 기기에 그 사흘의 다른 사진이 없어야 한다.
/// 석 장을 테스트들이 함께 쓴다. 그제의 것은 지우는 테스트만 쓴다.
@MainActor final class UserFlowTests: XCTestCase {
    private let app = XCUIApplication()
    /// 찍은 날과 넣은 사진. 테스트가 실패하면 xcodebuild 가 프로세스를 새로 띄우므로, 같은 날의 사진을 또 넣지 않게 적어 둔다.
    private static var added: [String: String] {
        get { UserDefaults.standard.dictionary(forKey: "added") as? [String: String] ?? [:] }
        set { UserDefaults.standard.set(newValue, forKey: "added") }
    }
    private static let album = "Flow \(Int.random(in: 1000...9999))"

    override func setUp() async throws {
        continueAfterFailure = false
        try await allowThisTest()
        for ago in 0..<3 where !Self.isInLibrary(ago) { Self.added[Self.day(ago)] = try Self.add(takenAt: Self.date(ago)) }
        app.resetAuthorizationStatus(for: .photos)
        app.launchArguments = ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR", "-fakeStaysShown", "YES"]
        app.launch()
        XCTAssertTrue(app.buttons["허용"].appears())
        app.buttons["허용"].tap()
        SystemWindows.answer(.full)
        XCTAssertTrue(photo(0).appears())
    }

    override func tearDown() async throws {
        SystemWindows.dismissLeftover()
        app.terminate()
    }

    /// 모두 끝난 뒤에 한 번만 지운다. 창이 뜨지 않은 지우기는 끝나지 않고, 그 뒤에 사진을 넣고 빼는 일을 모두 막는다.
    override class func tearDown() {
        MainActor.assumeIsolated {
            let (photos, name) = (Array(added.values), album)
            delete { PHAssetChangeRequest.deleteAssets(Self.photos(photos)) }
            // 사진과 한꺼번에 지워도 창은 따로 뜬다.
            if albums(named: name).count > 0 {
                delete { PHAssetCollectionChangeRequest.deleteAssetCollections(albums(named: name)) }
            }
        }
        super.tearDown()
    }

    func testOpensAPhotoAndTurnsToTheNext() {
        photo(0).tap()
        XCTAssertTrue(eventually { opened(0).isHittable })
        app.swipeLeft()
        XCTAssertTrue(eventually { opened(1).isHittable })
    }

    func testDeletesAPhotoAndTellsHowToRecoverIt() {
        select(2)
        app.buttons["지우기"].tap()
        SystemWindows.agreeToDelete()

        XCTAssertTrue(photo(2).disappears())
        XCTAssertTrue(photo(1).exists)
        XCTAssertFalse(Self.isInLibrary(2))

        app.buttons["더보기"].tap()
        app.buttons["휴지통"].tap()
        XCTAssertTrue(app.staticTexts["되돌리는 방법"].appears())
    }

    func testAddsAPhotoToANewAlbum() {
        app.buttons["앨범"].tap()
        app.buttons["새 앨범"].tap()
        XCTAssertTrue(app.alerts["새 앨범"].appears())
        app.alerts.textFields.firstMatch.typeText(Self.album)
        app.alerts.buttons["만들기"].tap()
        XCTAssertTrue(app.staticTexts["앨범이 비어 있어요"].appears())

        app.buttons["사진"].firstMatch.tap()
        select(0)
        app.buttons["앨범에 넣기"].tap()
        app.buttons["\(Self.album), 0장"].tap()
        // 판이 닫힌 뒤에 뜬다. 닫히는 도중에 누르면 삼켜진다.
        XCTAssertTrue(app.staticTexts["‘\(Self.album)’에 1장 넣었어요"].appears())
        app.buttons["고르기 끝내기"].tap()
        app.buttons["앨범"].firstMatch.tap()

        XCTAssertTrue(app.navigationBars[Self.album].appears())
        XCTAssertTrue(photo(0).appears())
        XCTAssertEqual(app.photos.count, 1)
    }

    func testOpensTheDayFromTheCalendar() {
        app.buttons["달력"].tap()
        let day = Self.date(1).formatted(Date.FormatStyle(date: .complete, locale: Self.korean))
        app.buttons["\(day), 사진 1장"].tap()

        XCTAssertTrue(app.navigationBars[Self.date(1).formatted(Date.FormatStyle(date: .long, locale: Self.korean))].appears())
        XCTAssertTrue(photo(1).appears())
        XCTAssertEqual(app.photos.count, 1)
    }

    // MARK: 화면

    private static let korean = Locale(identifier: "ko_KR")

    /// 자정에 돌아도 앞날이 되지 않는다. 앱이 켜져 있는 동안 날이 바뀌어도 이름은 그대로다.
    private static let now = Date.now

    private static func date(_ ago: Int) -> Date { Calendar.current.date(byAdding: .day, value: -ago, to: now)! }

    private static func day(_ ago: Int) -> String { date(ago).formatted(Date.ISO8601FormatStyle(timeZone: .current).year().month().day()) }

    /// [ago] 일 전에 찍은 사진을 앱이 읽는 말.
    private func name(of ago: Int) -> String { "\(Self.date(ago).formatted(Date.FormatStyle(date: .long, locale: Self.korean))) 사진" }

    private func photo(_ ago: Int) -> XCUIElement { app.photos.matching(NSPredicate(format: "label == %@", name(of: ago))).firstMatch }

    private func select(_ ago: Int) {
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        photo(ago).tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
    }

    /// 전체 화면에 크게 나온 사진. 격자의 칸은 그림이 아니라 단추다.
    private func opened(_ ago: Int) -> XCUIElement { app.images.matching(NSPredicate(format: "label == %@", name(of: ago))).firstMatch }

    // MARK: 기기의 사진

    /// 사진을 넣고 지우는 것은 앱이 아니라 테스트라서 테스트도 권한을 받는다.
    private func allowThisTest() async throws {
        guard PHPhotoLibrary.authorizationStatus(for: .readWrite) != .authorized else { return }
        let asking = Task.detached { await PHPhotoLibrary.requestAuthorization(for: .readWrite) }
        SystemWindows.answer(.full)
        let answer = await asking.value
        XCTAssertEqual(answer, .authorized)
    }

    /// 바꾸는 일은 사진 라이브러리의 스레드에서 돈다.
    private nonisolated static func add(takenAt date: Date) throws -> String? {
        var added: String?
        try PHPhotoLibrary.shared().performChangesAndWait {
            let picture = UIGraphicsImageRenderer(size: CGSize(width: 400, height: 300)).image { context in
                UIColor.systemTeal.setFill()
                context.fill(CGRect(x: 0, y: 0, width: 400, height: 300))
            }
            let request = PHAssetChangeRequest.creationRequestForAsset(from: picture)
            request.creationDate = date
            added = request.placeholderForCreatedAsset?.localIdentifier
        }
        return added
    }

    private static func isInLibrary(_ ago: Int) -> Bool { added[day(ago)].map { photos([$0]).count > 0 } ?? false }

    private nonisolated static func photos(_ ids: [String]) -> PHFetchResult<PHAsset> {
        PHAsset.fetchAssets(withLocalIdentifiers: ids, options: nil)
    }

    private nonisolated static func albums(named name: String) -> PHFetchResult<PHAssetCollection> {
        let options = PHFetchOptions()
        options.predicate = NSPredicate(format: "localizedTitle == %@", name)
        return PHAssetCollection.fetchAssetCollections(with: .album, subtype: .albumRegular, options: options)
    }

    /// 정리일 뿐이라 창이 뜨지 않으면 남겨 둔다.
    private static func delete(_ change: @escaping @Sendable () -> Void) {
        PHPhotoLibrary.shared().performChanges(change, completionHandler: nil)
        if SystemWindows.alert.appears() { SystemWindows.agreeToDelete() }
    }
}
