import XCTest

extension XCUIApplication {
    /// 두 곳을 거의 함께 누른다. 세로 화면에서만 맞다. `tap()` 은 움직임이 끝나기를 기다려서 화면이 바뀌는 동안에는 누를 수 없다.
    /// [secondAt] 은 둘째 것의 왼쪽 끝에서 얼마나 떨어진 곳을 누르는지다. 0 부터 1 까지.
    /// 공개된 방법이 없어 XCTest 안의 것을 부른다. 테스트에만 있고 앱에는 들어가지 않는다.
    @MainActor func tapTogether(_ first: XCUIElement, _ second: XCUIElement, secondAt spot: CGFloat = 0.5) throws {
        typealias NewTouch = @convention(c) (AnyObject, Selector, CGPoint, Double) -> Unmanaged<AnyObject>
        typealias LiftUp = @convention(c) (AnyObject, Selector, Double) -> Void
        typealias NewRecord = @convention(c) (AnyObject, Selector, NSString, Int) -> Unmanaged<AnyObject>
        typealias Add = @convention(c) (AnyObject, Selector, AnyObject) -> Void
        typealias Send = @convention(c) (AnyObject, Selector, AutoreleasingUnsafeMutablePointer<NSError?>?) -> Bool

        func make(_ name: String) throws -> NSObject {
            let type = try XCTUnwrap(NSClassFromString(name) as? NSObject.Type)
            return try XCTUnwrap(type.perform(NSSelectorFromString("alloc")).takeUnretainedValue() as? NSObject)
        }
        func method<T>(_ name: String, of object: NSObject, as _: T.Type) throws -> (T, Selector) {
            let selector = NSSelectorFromString(name)
            XCTAssertTrue(object.responds(to: selector), "이 Xcode 의 XCTest 에는 \(name) 이 없다")
            return (unsafeBitCast(object.method(for: selector), to: T.self), selector)
        }

        let points = [(first, 0.5), (second, spot)].map { CGPoint(x: $0.frame.minX + $0.frame.width * $1, y: $0.frame.midY) }
        let newRecord = try make("XCSynthesizedEventRecord")
        let (initRecord, record) = try method("initWithName:interfaceOrientation:", of: newRecord, as: NewRecord.self)
        let events = try XCTUnwrap(initRecord(newRecord, record, "tapTogether", 1).takeRetainedValue() as? NSObject)
        for (index, point) in points.enumerated() {
            let start = Double(index) * 0.06
            let newTouch = try make("XCPointerEventPath")
            let (initTouch, touch) = try method("initForTouchAtPoint:offset:", of: newTouch, as: NewTouch.self)
            let path = try XCTUnwrap(initTouch(newTouch, touch, point, start).takeRetainedValue() as? NSObject)
            let (liftUp, lift) = try method("liftUpAtOffset:", of: path, as: LiftUp.self)
            liftUp(path, lift, start + 0.03)
            let (addPath, add) = try method("addPointerEventPath:", of: events, as: Add.self)
            addPath(events, add, path)
        }
        let (send, synthesize) = try method("synthesizeWithError:", of: events, as: Send.self)
        var error: NSError?
        XCTAssertTrue(send(events, synthesize, &error), "\(String(describing: error))")
    }
}
