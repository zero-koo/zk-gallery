import SwiftUI
import UIKit.UIGestureRecognizerSubclass

/// 길게 누른 채 끄는 동안. 누른 사진부터 손가락이 있는 사진까지 고르고, 되짚으면 놓는다.
struct DragSelect {
    let from: Photo.ID
    /// 누르기 전에 골라 둔 것. 되짚어 끌어도 남는다.
    let base: Set<Photo.ID>
    /// 화면 위에서 잰 손가락의 자리. 넘기는 동안 제목이 접히므로 제목 아래에서 재면 어긋난다.
    var finger: CGPoint
    /// 손가락이 있는 사진. 바뀔 때만 다시 고른다.
    var end: Int?
    /// 길게 누른 손가락의 떨림은 끄는 것이 아니다. 끝줄을 누르고 있으면 격자가 저절로 넘어간다.
    var isDragging = false

    private static let slop: CGFloat = 10
    /// 격자의 위나 아래에서 이 안으로 끌면 격자가 넘어간다.
    private static let edge: CGFloat = 72
    /// 끝까지 끌었을 때 1초에 넘어가는 높이.
    private static let fastest: CGFloat = 2400

    mutating func move(to finger: CGPoint) {
        if hypot(finger.x - self.finger.x, finger.y - self.finger.y) > Self.slop { isDragging = true }
        if isDragging { self.finger = finger }
    }

    /// 1초에 넘어갈 높이. [top] 은 제목의 아래다. 끝에 가까울수록 빠르고, 위로 넘기면 음수다.
    func speed(in viewport: CGFloat, below top: CGFloat) -> CGFloat {
        guard isDragging else { return 0 }
        let y = finger.y - top
        let above = min(max((Self.edge - y) / Self.edge, 0), 1)
        let below = min(max((y - viewport + Self.edge) / Self.edge, 0), 1)
        return (below * below - above * above) * Self.fastest
    }

    /// 고른 것. [from] 이 끄는 사이에 지워졌으면 nil 이다.
    func chosen(to end: Int, in photos: PhotosByDay) -> Set<Photo.ID>? {
        guard let start = photos.place(of: from) else { return nil }
        return base.union(photos.photos[min(start, end)...max(start, end)].lazy.map(\.id))
    }
}

/// 길게 누른 때부터 뗄 때까지 손가락을 따라간다. SwiftUI 의 길게 누르고 끌기는 격자를 넘기지 못하게 막는다.
struct LongPressDrag: UIGestureRecognizerRepresentable {
    let isEnabled: Bool
    let onStart: (CGPoint) -> Void
    let onMove: (CGPoint) -> Void
    let onEnd: () -> Void

    func makeUIGestureRecognizer(context _: Context) -> UILongPressGestureRecognizer { OneFinger() }

    func updateUIGestureRecognizer(_ recognizer: UILongPressGestureRecognizer, context _: Context) {
        if recognizer.isEnabled != isEnabled { recognizer.isEnabled = isEnabled }
    }

    func handleUIGestureRecognizerAction(_ recognizer: UILongPressGestureRecognizer, context: Context) {
        switch recognizer.state {
        case .began: onStart(context.converter.localLocation)
        case .changed: onMove(context.converter.localLocation)
        case .ended, .cancelled, .failed: onEnd()
        default: break
        }
    }

    /// 벌리려고 둘째 손가락을 대면 끌기를 그만둔다.
    private final class OneFinger: UILongPressGestureRecognizer {
        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
            if state == .began || state == .changed { state = .cancelled } else { super.touchesBegan(touches, with: event) }
        }
    }
}

/// 누르기. SwiftUI 의 `onTapGesture` 는 누른 직후 앱이 1초 넘게 멈추면 누름을 버린다.
struct Tap: UIGestureRecognizerRepresentable {
    let onTap: (CGPoint) -> Void

    func makeUIGestureRecognizer(context _: Context) -> UITapGestureRecognizer { UITapGestureRecognizer() }

    func handleUIGestureRecognizerAction(_: UITapGestureRecognizer, context: Context) { onTap(context.converter.localLocation) }
}
