import XCTest

/// 창의 크기는 아이패드에서만 바뀐다. CI 는 아이폰에서 돌아 창의 크기를 바꾸는 테스트를 건너뛴다.
extension XCUIApplication {
    var window: XCUIElement { windows.firstMatch }

    /// 창의 크기는 앱을 다시 켜도 남는다. 바꾸는 테스트는 꽉 채워 시작하고 꽉 채워 끝낸다.
    @MainActor func fillTheScreen() throws {
        let screen = XCUIScreen.main.screenshot().image.size
        if window.frame.size != screen { try doubleTap(emptyBar) }
        XCTAssertTrue(eventually { window.frame.size == screen && window.isStill })
    }

    /// 오른쪽 아래 모서리를 잡고 [corners] 를 차례로 지난다.
    @MainActor func dragCorner(through corners: [CGPoint]) throws {
        let corner = CGPoint(x: window.frame.maxX - 4, y: window.frame.maxY - 4)
        var path: TouchPath = [(0, corner), (0.3, corner)]
        for (index, point) in corners.enumerated() { path.append((0.3 + 0.7 * Double(index + 1), point)) }
        path.append((path.last!.at + 0.2, path.last!.point))
        try touch([path])
        XCTAssertTrue(eventually { window.isStill })
    }

    /// 단추도 제목도 없는 막대의 자리. 두 번 누르면 창이 꽉 차거나 앞의 크기로 돌아간다.
    var emptyBar: CGPoint { CGPoint(x: window.frame.midX + 80, y: window.frame.minY + 40) }

    @MainActor func doubleTap(_ point: CGPoint) throws {
        for _ in 0..<2 { try touch([[(0, point), (0.03, point)]]) }
    }
}
