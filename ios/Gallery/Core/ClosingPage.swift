import SwiftUI

/// 뒤로 가기로 닫히고 있는 화면인지. 닫히는 화면도 움직임이 끝날 때까지 누름을 받는다.
/// NavigationStack 의 path 로는 알 수 없다. 메인 스레드가 바쁘면 뒤로 다음의 누름보다 늦게 바뀐다.
@MainActor final class ClosingPage {
    fileprivate weak var mark: UIView?

    var isClosing: Bool {
        guard let mark else { return false }
        let above = sequence(first: mark as UIResponder, next: \.next)
        guard let navigation = above.lazy.compactMap({ $0 as? UINavigationController }).first else { return false }
        return !navigation.viewControllers.contains { mark.isDescendant(of: $0.view) }
    }
}

/// 그 화면의 안에 두는 보이지 않는 자리.
struct ClosingPageMark: UIViewRepresentable {
    let page: ClosingPage

    func makeUIView(context: Context) -> UIView {
        let mark = UIView()
        mark.isUserInteractionEnabled = false
        page.mark = mark
        return mark
    }

    func updateUIView(_ mark: UIView, context: Context) {}
}
