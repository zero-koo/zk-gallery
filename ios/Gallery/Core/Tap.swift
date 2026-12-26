import SwiftUI

/// 누르기. SwiftUI 의 `onTapGesture` 는 누른 직후 앱이 1초 넘게 멈추면 누름을 버린다.
struct Tap: UIGestureRecognizerRepresentable {
    let onTap: (CGPoint) -> Void

    func makeUIGestureRecognizer(context _: Context) -> UITapGestureRecognizer { UITapGestureRecognizer() }

    func handleUIGestureRecognizerAction(_: UITapGestureRecognizer, context: Context) { onTap(context.converter.localLocation) }
}
