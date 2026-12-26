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

    func makeUIGestureRecognizer(context _: Context) -> LongPress {
        let press = LongPress()
        press.isEnabled = isEnabled
        return press
    }

    func handleUIGestureRecognizerAction(_ recognizer: LongPress, context: Context) {
        switch recognizer.state {
        case .began: onStart(context.converter.localLocation)
        case .changed: onMove(context.converter.localLocation)
        case .ended, .cancelled, .failed: onEnd()
        default: break
        }
    }
}

/// 한 손가락으로 길게 누르기. 앱이 멈췄다 풀리면 UIKit 의 것은 그 사이에 뗀 짧은 누름도 길게 누른 것으로 받을 때가 있다.
final class LongPress: UIGestureRecognizer {
    private static let time: TimeInterval = 0.5
    private static let slop: CGFloat = 10
    private var start = CGPoint.zero
    private var due: TimeInterval = 0
    private var clock: CADisplayLink?

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesBegan(touches, with: event)
        // 벌리려고 둘째 손가락을 대면 끌기를 그만둔다.
        guard numberOfTouches == 1 else { return stop(.cancelled) }
        start = location(in: nil)
        due = CACurrentMediaTime() + Self.time
        // 화면을 갱신할 때마다 밀린 손짓이 먼저 오고 이것이 불린다. 멈춘 사이에 손을 뗐으면 불리기 전에 끝난다.
        clock = CADisplayLink(target: self, selector: #selector(tick))
        clock?.add(to: .main, forMode: .common)
    }

    @objc private func tick() {
        guard CACurrentMediaTime() >= due else { return }
        stopClock()
        if state == .possible { state = .began }
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesMoved(touches, with: event)
        if isPressed {
            state = .changed
        } else if hypot(location(in: nil).x - start.x, location(in: nil).y - start.y) > Self.slop {
            stop(.failed)
        }
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesEnded(touches, with: event)
        stop(.ended)
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) {
        super.touchesCancelled(touches, with: event)
        stop(.cancelled)
    }

    override func reset() {
        super.reset()
        stopClock()
    }

    private var isPressed: Bool { state == .began || state == .changed }

    private func stop(_ end: State) {
        stopClock()
        if isPressed { state = end } else if state == .possible { state = .failed }
    }

    private func stopClock() {
        clock?.invalidate()
        clock = nil
    }
}
