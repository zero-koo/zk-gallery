import XCTest

/// 가짜 앨범은 `FakeAlbums` 에 있다. 「가족」에는 사진이 두 장 있다.
@MainActor final class AlbumTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testMakesRenamesAndDeletesAnAlbum() {
        launch()
        app.buttons["새 앨범"].tap()
        XCTAssertTrue(app.alerts["새 앨범"].appears())
        XCTAssertFalse(app.alerts.buttons["만들기"].isEnabled)
        type("Trip", toRead: "Trip", then: "만들기")
        XCTAssertTrue(app.navigationBars["Trip"].appears())
        XCTAssertTrue(app.staticTexts["앨범이 비어 있어요"].appears())

        app.buttons["앨범 관리"].tap()
        app.buttons["이름 바꾸기"].tap()
        XCTAssertTrue(app.alerts["이름 바꾸기"].appears())
        type("2", toRead: "Trip2", then: "저장")
        XCTAssertTrue(app.navigationBars["Trip2"].appears())

        app.buttons["앨범 관리"].tap()
        app.buttons["앨범 지우기"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
        XCTAssertTrue(app.buttons["Trip2"].disappears())
    }

    func testAddsSelectedPhotosAndCountsOnlyNewOnes() {
        launch(["-fakeStaysShown", "YES"])
        app.buttons["사진"].tap()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        // 셋째 사진은 이미 「가족」에 있다.
        for (chosen, photo) in [0, 1, 4].enumerated() {
            app.photos.element(boundBy: photo).tap()
            XCTAssertTrue(app.navigationBars["\(chosen + 1)장 고름"].appears())
        }
        app.buttons["앨범에 넣기"].tap()
        app.buttons["가족, 2장"].tap()
        XCTAssertTrue(app.staticTexts["‘가족’에 2장 넣었어요"].appears())
        XCTAssertTrue(app.navigationBars["3장 고름"].exists)

        app.buttons["앨범에 넣기"].tap()
        XCTAssertTrue(app.buttons["가족, 4장"].appears())
        app.buttons["가족, 4장"].tap()
        XCTAssertTrue(app.staticTexts["이미 ‘가족’에 있어요"].appears())
    }

    func testMakesAnAlbumWhileAdding() {
        launch(["-fakeStaysShown", "YES"])
        app.buttons["사진"].tap()
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.buttons["앨범에 넣기"].appears())
        app.buttons["앨범에 넣기"].tap()
        app.buttons["새 앨범"].firstMatch.tap()
        XCTAssertTrue(app.alerts["새 앨범"].appears())
        type("Trip", toRead: "Trip", then: "만들어 넣기")
        XCTAssertTrue(app.staticTexts["‘Trip’에 1장 넣었어요"].appears())
    }

    /// 닫기도 메뉴도 없는 화면에 갇히지 않는다.
    func testAnAlbumDeletedElsewhereWhileSelectingEndsSelecting() {
        launch(["-fakeAlbums", "deletedElsewhere"])
        app.buttons["여름 바다"].tap()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.firstMatch.tap()
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
        XCTAssertTrue(app.buttons["달력"].appears())
        XCTAssertFalse(app.buttons["지우기"].exists)
    }

    func testRemovingTheLastPhotoReturnsToTheAlbum() {
        launch()
        app.buttons["가족"].tap()
        app.photos.firstMatch.tap()
        for _ in 0..<2 {
            XCTAssertTrue(app.buttons["앨범에 넣기"].appears())
            // 아래에 깔린 화면의 메뉴에도 같은 이름이 있다. 전체 화면의 것이 위쪽에 있다.
            app.buttons.matching(identifier: "더보기").allElementsBoundByIndex.min { $0.frame.minY < $1.frame.minY }?.tap()
            app.buttons["앨범에서 빼기"].tap()
            XCTAssertTrue(app.alerts["1장을 앨범에서 뺄까요?"].appears())
            app.alerts.buttons["빼기"].tap()
            XCTAssertTrue(app.alerts.firstMatch.disappears())
        }
        XCTAssertTrue(app.staticTexts["앨범이 비어 있어요"].appears())
        app.buttons["사진 보러 가기"].tap()
        XCTAssertTrue(eventually { app.photos.count > 5 })
    }

    func testRemovingSelectedPhotosEndsSelecting() {
        launch()
        app.buttons["가족"].tap()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.firstMatch.tap()
        app.buttons["더보기"].tap()
        app.buttons["앨범에서 빼기"].tap()
        app.alerts.buttons["빼기"].tap()
        XCTAssertTrue(app.buttons["고르기"].appears())
        XCTAssertTrue(eventually { app.photos.count == 1 })
    }

    func testDeletingAPhotoInAnAlbumTakesItOut() {
        launch()
        app.buttons["가족"].tap()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.firstMatch.tap()
        app.buttons["지우기"].tap()
        XCTAssertTrue(eventually { app.photos.count == 1 })
        XCTAssertTrue(app.buttons["앨범 관리"].appears())
    }

    func testChoosesACoverAndGoesBackToTheAutomaticOne() {
        launch()
        app.buttons["여름 바다"].tap()
        openCovers()
        app.photos.element(boundBy: 3).tap()
        XCTAssertTrue(app.navigationBars["여름 바다"].appears())
        openCovers()
        XCTAssertTrue(app.buttons["자동으로 되돌리기"].appears())
        app.buttons["자동으로 되돌리기"].tap()
        XCTAssertTrue(app.navigationBars["여름 바다"].appears())
        openCovers()
        XCTAssertTrue(app.buttons["자동으로 되돌리기"].disappears())
    }

    func testDeviceAlbumsCannotBeManaged() {
        launch()
        app.buttons["기기 앨범"].tap()
        XCTAssertTrue(app.buttons["여름 바다"].disappears())
        app.buttons["스크린샷"].tap()
        XCTAssertTrue(app.photos.firstMatch.appears())
        XCTAssertFalse(app.buttons["앨범 관리"].exists)
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.buttons["정보"].appears())
    }

    func testLeavesAnAlbumDeletedInAnotherApp() {
        launch(["-fakeAlbums", "deletedElsewhere"])
        app.buttons["여름 바다"].tap()
        XCTAssertTrue(app.photos.firstMatch.appears())
        // 별을 바꾸면 라이브러리가 바뀌었다고 알린다.
        app.photos.firstMatch.tap()
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(app.staticTexts["더 이상 없는 사진이에요"].appears())
        app.buttons["뒤로"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
    }

    func testAPhotoUnstarredInFavoritesStaysUntilTheViewerCloses() {
        launch()
        app.buttons["더보기"].tap()
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH '즐겨찾기'")).firstMatch.tap()
        XCTAssertTrue(app.navigationBars["즐겨찾기"].appears())
        let first = app.photos.firstMatch.label
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.switches["즐겨찾기"].appears())
        app.switches["즐겨찾기"].tap()
        XCTAssertTrue(eventually { app.switches["즐겨찾기"].value as? String == "0" })
        XCTAssertFalse(app.staticTexts["더 이상 없는 사진이에요"].exists)
        app.buttons["뒤로"].tap()
        XCTAssertTrue(app.navigationBars["즐겨찾기"].appears())
        XCTAssertTrue(eventually { app.photos.firstMatch.exists && app.photos.firstMatch.label != first })
    }

    func testWithoutAlbumsSaysSo() {
        launch(["-fakeAlbums", "none"])
        XCTAssertTrue(app.staticTexts["아직 만든 앨범이 없어요"].appears())
        app.buttons["기기 앨범"].tap()
        XCTAssertTrue(app.staticTexts["아직 사진이 없어요"].appears())
    }

    /// 키보드가 처음 뜰 때는 친 글이 몇 초 뒤에 들어온다. 그 전에는 단추가 꺼져 있거나 옛 이름으로 끝난다.
    private func type(_ text: String, toRead name: String, then button: String) {
        let field = app.alerts.textFields.firstMatch
        field.typeText(text)
        XCTAssertTrue(eventually { field.value as? String == name })
        XCTAssertTrue(eventually { app.alerts.buttons[button].isEnabled })
        app.alerts.buttons[button].tap()
    }

    private func openCovers() {
        app.buttons["앨범 관리"].tap()
        app.buttons["표지 고르기"].tap()
        XCTAssertTrue(app.navigationBars["표지 고르기"].appears())
    }

    private func launch(_ arguments: [String] = []) {
        app.launchArguments =
            ["-fakePhotoAccess", "full", "-fakePhotos", "300", "-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR"] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
    }
}
