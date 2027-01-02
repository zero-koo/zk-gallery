import XCTest

/// 손가락 하나가 지나는 길. 시각은 초다.
typealias TouchPath = [(at: Double, point: CGPoint)]

extension XCUIApplication {
    /// 두 곳을 거의 함께 누른다. 세로 화면에서만 맞다. `tap()` 은 움직임이 끝나기를 기다려서 화면이 바뀌는 동안에는 누를 수 없다.
    /// [secondAt] 은 둘째 것의 왼쪽 끝에서 얼마나 떨어진 곳을 누르는지다. 0 부터 1 까지.
    @MainActor func tapTogether(_ first: XCUIElement, _ second: XCUIElement, secondAt spot: CGFloat = 0.5) throws {
        let points = [(first, 0.5), (second, spot)].map { CGPoint(x: $0.frame.minX + $0.frame.width * $1, y: $0.frame.midY) }
        try touch(points.enumerated().map { [(Double($0) * 0.06, $1), (Double($0) * 0.06 + 0.03, $1)] })
    }

    /// 아래로 조금 끌고 멈춰 있다가, 그사이 돌린 화면을 넘길 만큼 옆으로 움직이고 뗀다. 돌리기 전이면 옆으로 움직여도 넘어가지 않는다.
    var fingerKeptDown: [TouchPath] {
        let from = CGPoint(x: window.frame.midX, y: window.frame.midY)
        let to = CGPoint(x: from.x, y: from.y + 60)
        let side = CGPoint(x: to.x + 120, y: to.y)
        return [[(0, from), (0.05, from), (0.5, to), (5, to), (6, side), (6.5, side)]]
    }

    /// 창의 가운데에서 [height] 만큼 위로 끌고 멈췄다 뗀다. `swipeUp()` 은 화면의 가운데에 있지 않은 창의 밖을 쓸 때가 있다.
    @MainActor func drag(up height: CGFloat) throws {
        let from = CGPoint(x: window.frame.midX, y: window.frame.midY + 100)
        let to = CGPoint(x: from.x, y: from.y - height)
        try touch([[(0, from), (0.05, from), (0.5, to), (0.8, to)]])
    }

    /// 길마다 손가락을 대고 움직였다 뗀다. 움직임이 끝나기를 기다리지 않는다. 세로 화면에서만 맞다.
    /// 공개된 방법이 없어 XCTest 안의 것을 부른다. 테스트에만 있고 앱에는 들어가지 않는다.
    /// [meanwhile] 은 손가락이 닿아 있는 동안 할 일이다. 손을 다 뗀 뒤에 돌아온다.
    @MainActor func touch(_ paths: [TouchPath], meanwhile: (() -> Void)? = nil) throws {
        typealias NewTouch = @convention(c) (AnyObject, Selector, CGPoint, Double) -> Unmanaged<AnyObject>
        typealias Move = @convention(c) (AnyObject, Selector, CGPoint, Double) -> Void
        typealias LiftUp = @convention(c) (AnyObject, Selector, Double) -> Void
        typealias NewRecord = @convention(c) (AnyObject, Selector, NSString, Int) -> Unmanaged<AnyObject>
        typealias Add = @convention(c) (AnyObject, Selector, AnyObject) -> Void
        typealias Send = @convention(c) @Sendable (AnyObject, Selector, AutoreleasingUnsafeMutablePointer<NSError?>?) -> Bool

        func make(_ name: String) throws -> NSObject {
            let type = try XCTUnwrap(NSClassFromString(name) as? NSObject.Type)
            return try XCTUnwrap(type.perform(NSSelectorFromString("alloc")).takeUnretainedValue() as? NSObject)
        }
        func method<T>(_ name: String, of object: NSObject, as _: T.Type) throws -> (T, Selector) {
            let selector = NSSelectorFromString(name)
            XCTAssertTrue(object.responds(to: selector), "이 Xcode 의 XCTest 에는 \(name) 이 없다")
            return (unsafeBitCast(object.method(for: selector), to: T.self), selector)
        }

        let newRecord = try make("XCSynthesizedEventRecord")
        let (initRecord, record) = try method("initWithName:interfaceOrientation:", of: newRecord, as: NewRecord.self)
        let events = try XCTUnwrap(initRecord(newRecord, record, "touch", 1).takeRetainedValue() as? NSObject)
        for touched in paths {
            let start = try XCTUnwrap(touched.first)
            let end = try XCTUnwrap(touched.last)
            let newTouch = try make("XCPointerEventPath")
            let (initTouch, touch) = try method("initForTouchAtPoint:offset:", of: newTouch, as: NewTouch.self)
            let path = try XCTUnwrap(initTouch(newTouch, touch, start.point, start.at).takeRetainedValue() as? NSObject)
            let (moveTo, move) = try method("moveToPoint:atOffset:", of: path, as: Move.self)
            for (from, to) in zip(touched, touched.dropFirst()) where from.point != to.point {
                for step in 1...20 {
                    let part = Double(step) / 20
                    let point = CGPoint(
                        x: from.point.x + (to.point.x - from.point.x) * part, y: from.point.y + (to.point.y - from.point.y) * part)
                    moveTo(path, move, point, from.at + (to.at - from.at) * part)
                }
            }
            let (liftUp, lift) = try method("liftUpAtOffset:", of: path, as: LiftUp.self)
            liftUp(path, lift, end.at)
            let (addPath, add) = try method("addPointerEventPath:", of: events, as: Add.self)
            addPath(events, add, path)
        }
        let (send, synthesize) = try method("synthesizeWithError:", of: events, as: Send.self)
        guard let meanwhile else {
            var error: NSError?
            return XCTAssertTrue(send(events, synthesize, &error), "\(String(describing: error))")
        }
        let lifted = XCTestExpectation(description: "손을 뗐다")
        nonisolated(unsafe) let sent = events
        Thread.detachNewThread {
            var error: NSError?
            XCTAssertTrue(send(sent, synthesize, &error), "\(String(describing: error))")
            lifted.fulfill()
        }
        meanwhile()
        XCTWaiter().wait(for: [lifted])
    }
}
