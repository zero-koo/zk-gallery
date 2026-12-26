import SwiftUI

/// 공유하려고 임시 폴더에 꺼낸 원본. 저마다 제 폴더에 있다.
struct SharedFiles: Identifiable {
    let urls: [URL]
    let id = UUID()

    init(_ urls: [URL]) {
        self.urls = urls
    }

    func remove() {
        for url in urls { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
    }
}

extension View {
    /// 꺼낸 원본이 있으면 이 단추에 붙여 시스템의 공유 판을 띄운다. 좁은 창에서는 아래에서 올라온다. 닫히면 꺼낸 원본을 지운다.
    func sharePanel(_ sharing: Sharing) -> some View { background { ShareAnchor(sharing: sharing) } }
}

/// 공유 판이 붙는 자리. SwiftUI 의 popover 에 넣으면 좁은 창에서 뒤의 화면이 사라져 UIKit 으로 바로 띄운다.
private struct ShareAnchor: UIViewRepresentable {
    let sharing: Sharing

    func makeUIView(context _: Context) -> ShareAnchorView { ShareAnchorView() }

    func updateUIView(_ view: ShareAnchorView, context: Context) {
        view.onClose = { sharing.ready = nil }
        view.theme = context.environment.colorScheme == .dark ? .dark : .light
        view.files = sharing.ready
    }

    static func dismantleUIView(_ view: ShareAnchorView, coordinator _: ()) { view.files = nil }
}

private final class ShareAnchorView: UIView {
    var onClose: () -> Void = {}
    var theme = UIUserInterfaceStyle.unspecified
    var files: SharedFiles? {
        didSet { if files?.id != oldValue?.id { filesChanged() } }
    }

    private weak var panel: UIActivityViewController?
    private let cover = UIView()

    init() {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        cover.backgroundColor = .black
        cover.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(hide), name: UIScene.didEnterBackgroundNotification, object: nil)
        center.addObserver(self, selector: #selector(unhide), name: UIScene.willEnterForegroundNotification, object: nil)
    }

    @available(*, unavailable) required init?(coder _: NSCoder) { fatalError("init(coder:)") }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        open()
    }

    private func filesChanged() {
        panel?.dismiss(animated: true)
        panel = nil
        open()
    }

    private func open() {
        guard let files, panel == nil, window != nil else { return }
        let panel = UIActivityViewController(activityItems: files.urls, applicationActivities: nil)
        panel.overrideUserInterfaceStyle = theme
        panel.popoverPresentationController?.sourceView = self
        panel.completionWithItemsHandler = { [weak self] activity, isDone, _, _ in
            // 고른 일을 그만두고 판으로 돌아올 때도 온다.
            let isBack = activity != nil && !isDone && self?.panel?.presentingViewController != nil
            if !isBack, self?.files?.id == files.id { self?.onClose() }
        }
        self.panel = panel
        presenter?.present(panel, animated: true)
    }

    private var presenter: UIViewController? {
        sequence(first: self as UIResponder) { $0.next }.lazy.compactMap { $0 as? UIViewController }.first
    }

    /// 앱을 전환하는 화면에 둘 그림에 사진이 남지 않게 한다.
    @objc private func hide() {
        guard let view = panel?.view else { return }
        cover.frame = view.bounds
        view.addSubview(cover)
    }

    @objc private func unhide() { cover.removeFromSuperview() }
}
