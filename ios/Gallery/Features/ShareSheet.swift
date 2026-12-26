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

/// 시스템의 공유 판. 닫히면 꺼낸 원본을 지운다.
struct ShareSheet: View {
    let files: SharedFiles

    var body: some View {
        ActivityView(urls: files.urls)
            .presentationDetents([.medium, .large])
            .onDisappear(perform: files.remove)
    }
}

private struct ActivityView: UIViewControllerRepresentable {
    let urls: [URL]

    func makeUIViewController(context _: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: urls, applicationActivities: nil)
    }

    func updateUIViewController(_: UIActivityViewController, context _: Context) {}
}
