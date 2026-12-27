import SwiftUI

/// `Toggle` 이나 그것이 든 화면에 붙인다. 시스템의 스위치(iOS 26.5)는 손이 닿고 0.01초 뒤에 타이머로 누름을 받는다.
/// 앱이 멈춰 손을 뗀 것이 타이머보다 먼저 오면 누름을 버리므로, 닿자마자 받게 한다.
struct SwitchTouch: UIGestureRecognizerRepresentable {
    func makeUIGestureRecognizer(context _: Context) -> UIGestureRecognizer { Recognizer() }

    /// 스위치가 손이 닿은 것을 알기 전에 `shouldReceive` 가 불린다. 누름은 스위치가 받는다.
    private final class Recognizer: UIGestureRecognizer {
        override func shouldReceive(_ event: UIEvent) -> Bool {
            for touch in event.allTouches ?? [] {
                let above = Array(sequence(first: touch.view, next: { $0?.superview }).compactMap(\.self))
                guard let end = above.firstIndex(where: { $0 is UISwitch }) else { continue }
                for case let press as UILongPressGestureRecognizer in above[...end].flatMap({ $0.gestureRecognizers ?? [] }) {
                    press.minimumPressDuration = 0
                }
            }
            return false
        }
    }
}
