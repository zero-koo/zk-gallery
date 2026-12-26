import Photos
import XCTest

/// 사용자가 하는 일을 기기의 실제 사진과 시스템의 창으로 처음부터 끝까지 따라간다. 갈래와 경계는 가짜 사진을 쓰는 다른 테스트가 본다.
/// 사진은 오늘, 어제, 그제의 한 장씩이라 날짜로 알아보고, 기기에 다른 사진이 있어도 격자의 맨 앞에 놓인다.
@MainActor final class UserFlowTests: XCTestCase {
    private let app = XCUIApplication()
    private var added: [String] = []

    override func setUp() async throws {
        continueAfterFailure = false
        try await allowThisTest()
        added = try Self.add(takenAt: (0..<3).map(date))
        app.resetAuthorizationStatus(for: .photos)
        app.launchArguments = ["-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR"]
        app.launch()
        XCTAssertTrue(app.buttons["허용"].appears())
        app.buttons["허용"].tap()
        SystemWindows.answer(.full)
        XCTAssertTrue(photo(0).appears())
    }

    override func tearDown() async throws {
        SystemWindows.dismissLeftover()
        app.terminate()
        try await deletePhotos()
    }

    func testOpensAPhotoAndTurnsToTheNext() {
        photo(0).tap()
        XCTAssertTrue(eventually { strip == name(of: 0) })
        app.swipeLeft()
        XCTAssertTrue(eventually { strip == name(of: 1) })
    }

    func testDeletesAPhotoAndTellsHowToRecoverIt() {
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        photo(0).tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        app.buttons["지우기"].tap()
        SystemWindows.agreeToDelete()

        XCTAssertTrue(photo(0).disappears())
        XCTAssertTrue(photo(1).exists)
        XCTAssertEqual(PHAsset.fetchAssets(withLocalIdentifiers: added, options: nil).count, 2)

        app.buttons["더보기"].tap()
        app.buttons["휴지통"].tap()
        XCTAssertTrue(app.staticTexts["되돌리는 방법"].appears())
    }

    func testOpensTheDayFromTheCalendar() {
        app.buttons["달력"].tap()
        let day = date(1).formatted(Date.FormatStyle(date: .complete, locale: korean))
        app.buttons["\(day), 사진 1장"].tap()

        XCTAssertTrue(app.navigationBars[date(1).formatted(Date.FormatStyle(date: .long, locale: korean))].appears())
        XCTAssertTrue(photo(1).appears())
        XCTAssertEqual(app.photos.count, 1)
    }

    // MARK: 화면

    private let korean = Locale(identifier: "ko_KR")

    /// 자정에 돌아도 앞날이 되지 않는다. 앱이 켜져 있는 동안 날이 바뀌어도 이름은 그대로다.
    private let now = Date.now

    private func date(_ ago: Int) -> Date { Calendar.current.date(byAdding: .day, value: -ago, to: now)! }

    /// [ago] 일 전에 찍은 사진을 앱이 읽는 말.
    private func name(of ago: Int) -> String { "\(date(ago).formatted(Date.FormatStyle(date: .long, locale: korean))) 사진" }

    private func photo(_ ago: Int) -> XCUIElement { app.photos.matching(NSPredicate(format: "label == %@", name(of: ago))).firstMatch }

    /// 전체 화면의 사진 띠가 읽는, 보고 있는 사진.
    private var strip: String? { app.otherElements["앞뒤 사진"].firstMatch.value as? String }

    // MARK: 기기의 사진

    /// 사진을 넣고 지우는 것은 앱이 아니라 테스트라서 테스트도 권한을 받는다.
    private func allowThisTest() async throws {
        guard PHPhotoLibrary.authorizationStatus(for: .readWrite) != .authorized else { return }
        async let status = PHPhotoLibrary.requestAuthorization(for: .readWrite)
        await Task.yield()
        SystemWindows.answer(.full)
        let answer = await status
        XCTAssertEqual(answer, .authorized)
    }

    /// 바꾸는 일은 사진 라이브러리의 스레드에서 돈다.
    private nonisolated static func add(takenAt dates: [Date]) throws -> [String] {
        var added: [String] = []
        try PHPhotoLibrary.shared().performChangesAndWait {
            for (index, date) in dates.enumerated() {
                let picture = UIGraphicsImageRenderer(size: CGSize(width: 400, height: 300)).image { context in
                    UIColor(hue: CGFloat(index) / 3, saturation: 0.6, brightness: 0.8, alpha: 1).setFill()
                    context.fill(CGRect(x: 0, y: 0, width: 400, height: 300))
                }
                let request = PHAssetChangeRequest.creationRequestForAsset(from: picture)
                request.creationDate = date
                if let photo = request.placeholderForCreatedAsset { added.append(photo.localIdentifier) }
            }
        }
        return added
    }

    private nonisolated static func delete(_ photos: [String]) async throws {
        try await PHPhotoLibrary.shared().performChanges {
            PHAssetChangeRequest.deleteAssets(PHAsset.fetchAssets(withLocalIdentifiers: photos, options: nil))
        }
    }

    private func deletePhotos() async throws {
        guard PHAsset.fetchAssets(withLocalIdentifiers: added, options: nil).count > 0 else { return }
        let deleting = Task { [added] in try await Self.delete(added) }
        await Task.yield()
        SystemWindows.agreeToDelete()
        try await deleting.value
    }
}
