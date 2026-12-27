import XCTest

/// 가짜 태그는 `FakeTags` 에 있다. 최근 사진 두 장에는 태그가 없고, 셋째부터 여섯째까지가 「음식」이다.
@MainActor final class TagTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testOpensLevelsAndFindsATagByItsWholeName() {
        launchTags()
        XCTAssertTrue(app.buttons["가족"].appears())
        XCTAssertEqual(app.buttons["가족"].value as? String, "12장")
        XCTAssertFalse(app.buttons["가족/제주"].exists)
        app.buttons["가족 아래의 태그"].tap()
        XCTAssertTrue(app.buttons["가족/제주"].appears())
        XCTAssertFalse(app.buttons["가족/제주/2026"].exists)

        app.searchFields.firstMatch.tap()
        app.searchFields.firstMatch.typeText("2026")
        XCTAssertTrue(app.buttons["가족/제주/2026"].appears())
        XCTAssertTrue(app.buttons["음식"].disappears())
        app.searchFields.firstMatch.typeText("x")
        XCTAssertTrue(app.staticTexts["찾는 태그가 없어요"].appears())
        app.searchFields.firstMatch.typeText(XCUIKeyboardKey.delete.rawValue)
        app.buttons["가족/제주/2026"].tap()
        XCTAssertTrue(app.navigationBars["가족/제주/2026"].appears())
        XCTAssertTrue(eventually { app.photos.count == 3 })
    }

    func testTagsOnePhotoWithANewTagAndTakesItOff() {
        launch()
        app.photos.firstMatch.tap()
        openSheet()
        type("Trip/Sea", into: app.textFields["태그 이름"])
        app.buttons["‘Trip/Sea’ 새로 달기"].tap()
        XCTAssertTrue(eventually { app.switches["Trip/Sea"].exists && app.switches["Trip/Sea"].value as? String == "1" })
        // 위의 태그도 생기지만 바로 달린 것은 아니다.
        XCTAssertEqual(app.switches["Trip"].value as? String, "0")
        app.switches["Trip/Sea"].tap()
        XCTAssertTrue(eventually { app.switches["Trip/Sea"].value as? String == "0" })
        // 이미 있는 태그는 새로 달기가 없다.
        type("trip/sea", into: app.textFields["태그 이름"])
        XCTAssertTrue(app.switches["Trip/Sea"].appears())
        XCTAssertFalse(app.buttons["‘trip/sea’ 새로 달기"].exists)
        type("a#b", over: "trip/sea", into: app.textFields["태그 이름"])
        XCTAssertTrue(app.staticTexts["# 은 맨 앞에만 쓸 수 있어요. 태그는 하나씩 달아 주세요."].appears())
    }

    func testTagsManyPhotosAndFillsInTheRest() {
        launch()
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        for (chosen, photo) in [0, 2].enumerated() {
            app.photos.element(boundBy: photo).tap()
            XCTAssertTrue(app.navigationBars["\(chosen + 1)장 고름"].appears())
        }
        openSheet()
        XCTAssertTrue(app.staticTexts["사진 2장의 태그"].appears())
        let some = app.switches["음식, 이 가운데 1장에 달려 있어요"]
        XCTAssertTrue(some.appears())
        some.tap()
        XCTAssertTrue(eventually { app.switches["음식"].exists && app.switches["음식"].value as? String == "1" })
        app.buttons["닫기"].tap()
        XCTAssertTrue(app.textFields["태그 이름"].disappears())
        XCTAssertTrue(app.navigationBars["2장 고름"].exists)
    }

    /// 판이 닫힐 때까지는 사진이 고른 채로 남아 잘못 뗀 것을 다시 달 수 있다.
    func testTakingTheOpenTagOffLeavesTheSheetOpen() {
        launchTags()
        app.buttons["반려동물"].tap()
        XCTAssertTrue(eventually { app.photos.count == 2 })
        app.buttons["고르기"].tap()
        XCTAssertTrue(app.navigationBars["0장 고름"].appears())
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.navigationBars["1장 고름"].appears())
        openSheet()
        app.switches["반려동물"].tap()
        XCTAssertTrue(eventually { app.switches["반려동물"].value as? String == "0" })
        app.buttons["닫기"].tap()
        XCTAssertTrue(app.buttons["고르기"].appears())
        XCTAssertTrue(eventually { app.photos.count == 1 })
    }

    func testRenamesMergesAndDeletesATag() {
        launchTags()
        app.buttons["음식"].tap()
        manage("이름 바꾸기")
        let field = app.textFields["태그 이름"]
        type("Food", over: "음식", into: field)
        XCTAssertFalse(app.buttons["합치기"].exists)
        app.buttons["저장"].tap()
        XCTAssertTrue(app.navigationBars["Food"].appears())

        manage("이름 바꾸기")
        type("가족", over: "Food", into: field)
        XCTAssertTrue(app.staticTexts["이미 있는 태그예요. 저장하면 두 태그가 합쳐지고 다시 나눌 수 없어요."].appears())
        app.buttons["합치기"].tap()
        XCTAssertTrue(app.navigationBars["가족"].appears())
        app.navigationBars.buttons["BackButton"].tap()
        // 한 장은 두 태그에 모두 달려 있었다.
        XCTAssertTrue(eventually { app.buttons["가족"].exists && app.buttons["가족"].value as? String == "15장" })
        app.buttons["가족"].tap()

        manage("태그 지우기")
        XCTAssertTrue(app.alerts["‘가족’ 태그를 지울까요?"].appears())
        XCTAssertTrue(app.alerts.staticTexts["아래의 태그 3개도 함께 지워요. 사진은 지워지지 않고 그대로 남아요."].exists)
        app.alerts.buttons["태그 지우기"].tap()
        XCTAssertTrue(app.buttons["여행"].appears())
        XCTAssertFalse(app.buttons["가족"].exists)
    }

    func testSaysSoWithoutTagsAndWhenTheyCannotBeRead() {
        launchTags("none")
        XCTAssertTrue(app.staticTexts["아직 태그가 없어요"].appears())
        launchTags("unreadable")
        XCTAssertTrue(app.staticTexts["태그를 읽지 못했어요"].appears())
        XCTAssertTrue(app.buttons["다시 시도"].exists)
    }

    func testIsAccessibleWithTheLargestText() throws {
        launchTags(arguments: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"])
        app.buttons["가족 아래의 태그"].tap()
        XCTAssertTrue(app.buttons["가족/부산"].appears())
        try app.audit()
        app.buttons["가족"].firstMatch.tap()
        app.photos.firstMatch.tap()
        openSheet()
        try app.audit()
    }

    private func openSheet() {
        XCTAssertTrue(eventually { app.buttons.matching(identifier: "태그").allElementsBoundByIndex.contains { $0.isHittable } })
        app.buttons.matching(identifier: "태그").allElementsBoundByIndex.first { $0.isHittable }?.tap()
        XCTAssertTrue(app.textFields["태그 이름"].appears())
    }

    private func manage(_ action: String) {
        XCTAssertTrue(app.buttons["태그 관리"].appears())
        app.buttons["태그 관리"].tap()
        app.buttons[action].tap()
    }

    /// 키보드가 처음 뜰 때는 친 글이 몇 초 뒤에 들어온다.
    private func type(_ text: String, over old: String = "", into field: XCUIElement) {
        XCTAssertTrue(field.appears())
        field.tap()
        field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: old.count) + text)
        XCTAssertTrue(eventually { field.value as? String == text })
    }

    private func launchTags(_ tags: String = "some", arguments: [String] = []) {
        launch(tags, arguments: arguments)
        app.buttons["앨범"].tap()
        XCTAssertTrue(app.navigationBars["앨범"].appears())
        app.navigationBars.buttons["태그"].tap()
        XCTAssertTrue(app.navigationBars["태그"].appears())
    }

    private func launch(_ tags: String = "some", arguments: [String] = []) {
        app.launchArguments =
            [
                "-fakePhotoAccess", "full", "-fakePhotos", "300", "-fakeTags", tags, "-AppleLanguages", "(ko)", "-AppleLocale", "ko_KR",
                "-fakeStaysShown", "YES",
            ] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}
