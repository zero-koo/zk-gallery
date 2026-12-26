import XCTest

/// iOS 가 앱 위에 띄우는 창. 글은 기기의 언어를 따르므로 단추를 자리로 고른다.
@MainActor enum SystemWindows {
    static let alert = XCUIApplication(bundleIdentifier: "com.apple.springboard").alerts.firstMatch

    /// 사진 권한을 묻는 창의 단추. 위에서부터다.
    enum PhotoAccess: Int {
        case partial, full, denied
    }

    static func answer(_ access: PhotoAccess) {
        XCTAssertTrue(alert.appears())
        XCTAssertEqual(alert.buttons.count, 3)
        alert.buttons.element(boundBy: access.rawValue).tap()
    }

    /// 사진을 지워도 되는지 묻는 창에서 지운다. 왼쪽이 거절이다.
    static func agreeToDelete() {
        XCTAssertTrue(alert.appears())
        XCTAssertEqual(alert.buttons.count, 2)
        alert.buttons.element(boundBy: 1).tap()
        XCTAssertTrue(alert.disappears())
    }

    /// 실패한 테스트가 남긴 창을 거절해 닫는다.
    static func dismissLeftover() {
        if alert.exists { alert.buttons.firstMatch.tap() }
    }
}
