#if DEBUG
    import UIKit

    /// `-fakeHang 1.3` 은 화면에 손이 닿을 때마다 메인 스레드를 1.3초 멈춘다. 그 사이에 손을 떼면 앱은 멈춤이 끝난 뒤에 안다.
    final class FakeHang: UIGestureRecognizer {
        private let time: TimeInterval

        static func start(_ time: TimeInterval) {
            _ = NotificationCenter.default.addObserver(forName: UIWindow.didBecomeVisibleNotification, object: nil, queue: nil) { note in
                let window = note.object as? UIWindow
                MainActor.assumeIsolated { window?.addGestureRecognizer(FakeHang(time)) }
            }
        }

        private init(_ time: TimeInterval) {
            self.time = time
            super.init(target: nil, action: nil)
            cancelsTouchesInView = false
        }

        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
            // 다른 인식기도 손이 닿은 것을 안 다음에 멈춘다.
            RunLoop.main.perform { [time] in usleep(UInt32(time * 1_000_000)) }
            state = .failed
        }
    }
#endif
