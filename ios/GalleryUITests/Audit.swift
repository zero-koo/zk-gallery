import XCTest

extension XCUIApplication {
    /// 지금 화면의 접근성을 본다. [isKnown] 이 참인 요소의 지적은 넘긴다.
    ///
    /// 요소 없이 읽을 말이 없다는 지적도 넘긴다. 앱이 바쁘면 XCTest 가 요소를 제때 읽지 못하고, 가리키는 요소 없이 읽을 말이 없다고 한다.
    /// 정말 읽을 말이 없는 요소는 앱이 바쁠 때도 지적에 함께 온다.
    @MainActor func audit(ignoring isKnown: @escaping (XCUIElement) -> Bool = { _ in false }) throws {
        try performAccessibilityAudit(for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait]) { issue in
            issue.element.map(isKnown) ?? (issue.auditType == .sufficientElementDescription)
        }
    }
}
