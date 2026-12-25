import SwiftUI

/// 옆으로 넘겨 보는 자리. 지금 장과 양옆 한 장씩만 둔다.
struct PhotoPager: UIViewRepresentable {
    let model: ViewerModel
    let onTap: () -> Void

    func makeUIView(context _: Context) -> PhotoPagerView {
        let view = PhotoPagerView(library: model.library)
        view.onMove = { [weak model] in model?.move(to: $0) }
        view.onLoading = { [weak model] in model?.loading = $0 }
        model.pager = view
        return view
    }

    func updateUIView(_ view: PhotoPagerView, context _: Context) {
        view.onTap = onTap
        view.show(model.pages)
    }
}

final class PhotoPagerView: UIView, UIScrollViewDelegate {
    var onMove: (CGFloat) -> Void = { _ in }
    var onLoading: (PhotoLoading) -> Void = { _ in }
    var onTap: () -> Void = {}

    private let library: any PhotoLibrary
    private let scroll = UIScrollView()
    private var pages: [ViewerPage] = []
    private var views: [Photo.ID: PhotoPageView] = [:]
    /// 넘기는 도중이면 두 장의 사이다.
    private var place: CGFloat = 0
    /// 스크롤에 놓은 장. 수만 장을 한 줄로 놓으면 멀리 있는 장의 자리가 소수점에서 어긋난다.
    private var span = 0..<0
    private var isPlacing = false
    private var glide: Glide?

    private static let gap: CGFloat = 16
    private static let reach = 500
    private var step: CGFloat { bounds.width + Self.gap }

    init(library: any PhotoLibrary) {
        self.library = library
        super.init(frame: .zero)
        scroll.isPagingEnabled = true
        scroll.showsHorizontalScrollIndicator = false
        scroll.showsVerticalScrollIndicator = false
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.clipsToBounds = false
        scroll.delegate = self
        clipsToBounds = true
        addSubview(scroll)
    }

    @available(*, unavailable) required init?(coder _: NSCoder) { fatalError("init(coder:)") }

    func show(_ new: ViewerPages) {
        guard new.pages != pages else { return }
        // 넘기는 도중에 목록이 바뀌어도 보던 장이 그대로 있다.
        let between = new.seen != nil && place.rounded() < CGFloat(pages.count) ? place - place.rounded() : 0
        let isSame = pages.indices.contains(Int(place.rounded())) && pages[Int(place.rounded())].id == new.seen?.id
        pages = new.pages
        put(at: CGFloat(new.current) + (isSame ? between : 0))
        settleIfStill()
    }

    /// 띠를 끄는 만큼 옮긴다.
    func move(to place: CGFloat) {
        glide?.stop()
        glide = nil
        put(at: min(max(place, 0), CGFloat(max(pages.count - 1, 0))))
        onMove(self.place)
    }

    /// 그 장까지 미끄러진다.
    func glide(to page: Int) {
        let target = CGFloat(min(max(page, 0), max(pages.count - 1, 0)))
        glide?.stop()
        guard !UIAccessibility.isReduceMotionEnabled else {
            move(to: target)
            return settleIfStill()
        }
        glide = Glide { [weak self] seconds in
            guard let self else { return false }
            let left = target - place
            let next = abs(left) < 0.002 ? target : target - left * exp(-seconds * 12)
            put(at: next)
            onMove(next)
            guard next == target else { return true }
            glide = nil
            settleIfStill()
            return false
        }
    }

    func retry() {
        current?.retry()
    }

    private var current: PhotoPageView? {
        let page = Int(place.rounded())
        return pages.indices.contains(page) ? views[pages[page].id] : nil
    }

    // MARK: 놓기

    override func layoutSubviews() {
        super.layoutSubviews()
        let frame = CGRect(x: 0, y: 0, width: step, height: bounds.height)
        guard bounds.width > 0, scroll.frame != frame else { return }
        isPlacing = true
        scroll.frame = frame
        isPlacing = false
        put(at: place)
        settleIfStill()
    }

    private func put(at place: CGFloat) {
        self.place = place
        guard bounds.width > 0 else { return }
        let near = Int(place.rounded())
        // 끄는 동안 앞뒤가 모자라지 않게 넉넉히 놓고, 끝에 가까워지면 다시 놓는다.
        let isNearEnd =
            (near - span.lowerBound < 2 && span.lowerBound > 0) || (span.upperBound - near < 3 && span.upperBound < pages.count)
        if !span.contains(near) || isNearEnd || span.upperBound > pages.count || span.count < min(pages.count, Self.reach) {
            span = max(near - Self.reach, 0)..<max(min(near + Self.reach + 1, pages.count), 0)
        }
        isPlacing = true
        scroll.contentSize = CGSize(width: step * CGFloat(span.count), height: bounds.height)
        scroll.contentOffset.x = (place - CGFloat(span.lowerBound)) * step
        isPlacing = false
        placePages()
    }

    private func placePages() {
        let near = Int(place.rounded())
        var kept: Set<Photo.ID> = []
        for index in max(near - 1, 0)..<max(min(near + 2, pages.count), max(near - 1, 0)) {
            let page = pages[index]
            guard let photo = page.photo else { continue }
            kept.insert(page.id)
            let view = views[page.id] ?? newPage()
            views[page.id] = view
            view.frame = CGRect(x: CGFloat(index - span.lowerBound) * step, y: 0, width: bounds.width, height: bounds.height)
            view.show(photo)
        }
        for (id, view) in views where !kept.contains(id) {
            view.stop()
            view.removeFromSuperview()
            views[id] = nil
        }
    }

    private func newPage() -> PhotoPageView {
        let view = PhotoPageView(library: library)
        view.onTap = { [weak self] in self?.onTap() }
        view.onLoading = { [weak self, weak view] loading in
            guard let self, view === current else { return }
            onLoading(loading)
        }
        scroll.addSubview(view)
        return view
    }

    // MARK: 멈춘 장

    /// 지나가는 장은 크게 읽지 않는다. 멈춘 한 장만 화면 크기로 읽고 iCloud 에서 받는다.
    private func settleIfStill() {
        guard bounds.width > 0, glide == nil, !scroll.isDragging, !scroll.isDecelerating, place == place.rounded() else { return }
        for view in views.values { view.isCurrent = view === current }
    }

    func scrollViewDidScroll(_: UIScrollView) {
        guard !isPlacing, bounds.width > 0 else { return }
        place = CGFloat(span.lowerBound) + scroll.contentOffset.x / step
        placePages()
        onMove(place)
    }

    func scrollViewWillBeginDragging(_: UIScrollView) {
        glide?.stop()
        glide = nil
    }

    func scrollViewDidEndDragging(_: UIScrollView, willDecelerate: Bool) {
        if !willDecelerate { snap() }
    }

    func scrollViewDidEndDecelerating(_: UIScrollView) { snap() }

    /// 낭독기로 넘기면 끌지 않고 움직인다.
    func scrollViewDidEndScrollingAnimation(_: UIScrollView) { snap() }

    private func snap() {
        put(at: min(max(place.rounded(), 0), CGFloat(max(pages.count - 1, 0))))
        onMove(place)
        settleIfStill()
    }

    override func willMove(toWindow newWindow: UIWindow?) {
        super.willMove(toWindow: newWindow)
        guard newWindow == nil else { return }
        glide?.stop()
        glide = nil
        for view in views.values { view.stop() }
    }
}

/// 화면을 그릴 때마다 지난 시간을 넘겨 부른다. 거짓을 주면 멈춘다.
private final class Glide: NSObject {
    private let onFrame: (Double) -> Bool
    private var link: CADisplayLink?

    init(onFrame: @escaping (Double) -> Bool) {
        self.onFrame = onFrame
        super.init()
        let link = CADisplayLink(target: self, selector: #selector(step))
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    @objc private func step(_ link: CADisplayLink) {
        if !onFrame(link.targetTimestamp - link.timestamp) { stop() }
    }

    func stop() {
        link?.invalidate()
        link = nil
    }
}
