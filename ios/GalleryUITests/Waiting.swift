import XCTest

/// 참이 될 때까지 화면을 다시 본다. 지난 시간이 아니라 본 횟수로 그만둔다.
/// CI 의 시뮬레이터는 통째로 몇십 초씩 멈춘다. 화면을 읽는 함수는 풀릴 때까지 기다렸다가 맞게 답하지만,
/// `XCTWaiter` 나 `waitForExistence(timeout:)` 처럼 시간을 재면 읽는 도중에 끊겨 한 번도 보지 못하고 실패한다.
@MainActor func eventually(_ condition: () -> Bool) -> Bool {
    for _ in 0..<60 {
        if condition() { return true }
        // 스레드를 재우면 `app.state` 가 바뀌지 않는다.
        RunLoop.current.run(until: .now + 0.5)
    }
    return false
}

extension XCUIElement {
    func appears() -> Bool { eventually { exists } }

    func disappears() -> Bool { eventually { !exists } }

    var isStill: Bool {
        let before = frame
        RunLoop.current.run(until: .now + 0.5)
        return frame == before
    }
}
