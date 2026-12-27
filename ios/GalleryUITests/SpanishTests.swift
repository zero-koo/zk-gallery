import XCTest

/// 다섯 언어 가운데 글이 가장 긴 스페인어를 가장 큰 글자로 본다.
@MainActor final class SpanishTests: XCTestCase {
    private let app = XCUIApplication()

    override func setUp() async throws {
        continueAfterFailure = false
    }

    func testMenuScreensAreUsableWithTheLargestText() throws {
        launch(["-fakeTags", "some"])
        for name in ["Fotos", "Calendario", "Mapa", "Álbumes", "Más"] { XCTAssertTrue(app.buttons[name].isHittable, name) }
        try app.audit()
        app.buttons["Calendario"].tap()
        XCTAssertTrue(eventually { app.buttons["Calendario"].isSelected })
        try app.audit()
        app.buttons["Álbumes"].tap()
        XCTAssertTrue(app.navigationBars["Álbumes"].appears())
        // 끝이 줄어드는 것을 보려고 길게 지은 앨범이 있다.
        try app.audit { $0.label.contains("이름이 아주 긴 앨범") }
        app.navigationBars.buttons["Etiquetas"].tap()
        XCTAssertTrue(app.navigationBars["Etiquetas"].appears())
        try app.audit()
    }

    func testMoreScreensAreUsableWithTheLargestText() throws {
        for screen in ["Papelera", "Configuración", "Acerca de la app"] {
            launch()
            app.buttons["Más"].tap()
            app.buttons[screen].tap()
            XCTAssertTrue(app.navigationBars[screen].appears())
            try app.audit()
        }
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Privacidad'")).firstMatch.tap()
        XCTAssertTrue(app.navigationBars["Privacidad"].appears())
        try app.audit()
    }

    func testViewerIsUsableWithTheLargestText() throws {
        launch()
        app.photos.firstMatch.tap()
        XCTAssertTrue(app.buttons["Información"].appears())
        for name in ["Atrás", "Información", "Compartir", "Eliminar"] { XCTAssertTrue(app.buttons[name].isHittable, name) }
        XCTAssertTrue(app.switches["Favoritos"].isHittable)
        try app.audit()
    }

    private func launch(_ arguments: [String] = []) {
        app.launchArguments =
            [
                "-AppleLanguages", "(es)", "-AppleLocale", "es_ES", "-fakePhotoAccess", "full", "-fakePhotos", "300",
                "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL",
            ] + arguments
        app.launch()
        XCTAssertTrue(app.photos.firstMatch.appears())
    }
}
