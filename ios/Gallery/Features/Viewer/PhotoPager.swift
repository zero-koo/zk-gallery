import SwiftUI

/// 라이브러리의 사진을 넘겨 보는 자리.
struct PhotoPager: UIViewRepresentable {
    let model: ViewerModel
    let onTap: () -> Void
    let onClose: () -> Void

    func makeUIView(context _: Context) -> PhotoPagerView<Photo> {
        let view = PhotoPagerView<Photo>(pictures: model.library)
        view.onMove = { [weak model] in model?.move(to: $0) }
        view.onLoading = { [weak model] in model?.loading = $0 }
        view.restoredZoom = model.restoredZoom
        model.pager = view
        return view
    }

    func updateUIView(_ view: PhotoPagerView<Photo>, context _: Context) {
        view.onTap = onTap
        view.onClose = onClose
        view.show(model.pages)
    }
}
