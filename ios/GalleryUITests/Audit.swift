import XCTest

extension XCUIApplication {
    /// 지금 화면의 접근성을 본다. [isKnown] 이 참인 요소의 지적은 넘긴다.
    ///
    /// 요소 없이 읽을 말이 없다는 지적도 넘긴다. 앱이 바쁘면 XCTest 가 요소를 제때 읽지 못하고, 가리키는 요소 없이 읽을 말이 없다고 한다.
    /// 정말 읽을 말이 없는 요소는 앱이 바쁠 때도 지적에 함께 온다.
    ///
    /// XCTest 는 20초 안에 끝나지 않은 검사를 버린다. CI 의 시뮬레이터가 멈추면 앱을 보기도 전에 그 시간이 다 간다.
    /// 그렇게 버린 검사만 세 번까지 한다. 지적이 나온 검사는 다시 하지 않는다. 앱이 멈춘 탓일 수도 있어 다시 한 때를 남긴다(ADR 0030).
    @MainActor func audit(
        ignoring isKnown: @escaping (XCUIElement) -> Bool = { _ in false }, file: String = #fileID, line: Int = #line
    ) throws {
        for left in (0..<3).reversed() {
            let start = Date.now
            do {
                return try performAccessibilityAudit(
                    for: [.hitRegion, .sufficientElementDescription, .textClipped, .trait]
                ) { issue in
                    issue.element.map(isKnown) ?? (issue.auditType == .sufficientElementDescription)
                }
            } catch let error as NSError where error.isUnfinishedAudit && left > 0 {
                XCTContext.runActivity(named: "접근성 검사가 시간 안에 끝나지 않아 다시 한다") { _ in }
                try noteUnfinishedAudit("\(file):\(line)", from: start)
            }
        }
    }
}

/// `ios/test.sh` 가 준 파일에 한 줄을 더한다. 검사의 요약에 나온다. 다른 데서 돌리면 파일이 없어 적지 않는다.
private func noteUnfinishedAudit(_ place: String, from start: Date) throws {
    guard let path = ProcessInfo.processInfo.environment["UNFINISHED_AUDITS"] else { return }
    let file = try XCTUnwrap(FileHandle(forWritingAtPath: path), "\(path) 을 열지 못했다")
    try file.seekToEnd()
    try file.write(contentsOf: Data("\(place)\t\(start.formatted(.iso8601))\t\(Int(-start.timeIntervalSinceNow))\n".utf8))
    try file.close()
}

extension NSError {
    /// "Audit failed to complete in time"
    fileprivate var isUnfinishedAudit: Bool {
        domain == "com.apple.xcode.xctest.accessibilityAudit" && code == -56
    }
}
