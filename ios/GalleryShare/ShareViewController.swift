import SwiftUI
import UIKit

/// 다른 앱의 공유 메뉴에서 이 앱을 고르면 iOS 가 여는 화면. 앱을 열지 않고 받은 사진을 여기서 보인다.
final class ShareViewController: UIViewController {
    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        // 지난번에 읽는 도중 꺼졌으면 시스템이 만든 사본이 남아 있다.
        Self.deleteCopies()
        let items = extensionContext?.inputItems as? [NSExtensionItem] ?? []
        let photos = BorrowedPhotos(items.flatMap { $0.attachments ?? [] })
        let screen = UIHostingController(rootView: BorrowedScreen(model: photos) { [weak self] in self?.close() })
        addChild(screen)
        screen.view.frame = view.bounds
        screen.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(screen.view)
        screen.didMove(toParent: self)
    }

    /// 끌어내려 닫을 때 온다. 단추로 닫으면 이것이 불리기 전에 확장이 끝난다.
    override func viewDidDisappear(_ animated: Bool) {
        super.viewDidDisappear(animated)
        Self.deleteCopies()
    }

    private func close() {
        Self.deleteCopies()
        extensionContext?.completeRequest(returningItems: nil)
    }

    /// 시스템은 받은 파일의 사본을 확장의 임시 폴더에 만들고, 다 읽으면 지운다. 읽는 도중에 닫으면 남는다.
    private static func deleteCopies() {
        let files = FileManager.default
        for copy in (try? files.contentsOfDirectory(at: .temporaryDirectory, includingPropertiesForKeys: nil)) ?? [] {
            try? files.removeItem(at: copy)
        }
    }
}
