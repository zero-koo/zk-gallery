import UIKit

/// 옆으로 넘겨 보는 자리. 지금 장과 양옆 한 장씩만 둔다.
final class PhotoPagerView<Viewed: ViewedPhoto>: UIView, UIScrollViewDelegate, UIGestureRecognizerDelegate {
    var onMove: (CGFloat) -> Void = { _ in }
    var onLoading: (PhotoLoading) -> Void = { _ in }
    var onTap: () -> Void = {}
    /// 시스템의 전환이 놓친, 아래로 빠르게 쓴 것.
    var onClose: () -> Void = {}

    /// 되살린 사진에서 키워 보던 곳. 처음 놓은 장에 한 번 쓴다.
    var restoredZoom: PhotoZoom?

    private let pictures: any PhotoPictures
    private let scroll = UIScrollView()
    private var pages: [ViewerPage<Viewed>] = []
    private var views: [Viewed.ID: PhotoPageView] = [:]
    /// 넘기는 도중이면 두 장의 사이다.
    private var place: CGFloat = 0
    /// 스크롤에 놓은 장. 수만 장을 한 줄로 놓으면 멀리 있는 장의 자리가 소수점에서 어긋난다.
    private var span = 0..<0
    private var isPlacing = false
    private var glide: Glide?
    private var loading = PhotoLoading.ready

    private let gap: CGFloat = 16
    private let reach = 500
    private var step: CGFloat { bounds.width + gap }

    init(pictures: any PhotoPictures) {
        self.pictures = pictures
        super.init(frame: .zero)
        scroll.isPagingEnabled = true
        scroll.showsHorizontalScrollIndicator = false
        scroll.showsVerticalScrollIndicator = false
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.clipsToBounds = false
        scroll.delegate = self
        clipsToBounds = true
        addSubview(scroll)

        let touch = TouchDown()
        touch.onTouch = { [weak self] in self?.catchGlide() }
        addGestureRecognizer(touch)

        let swipe = UISwipeGestureRecognizer(target: self, action: #selector(swipedDown))
        swipe.direction = .down
        swipe.delegate = self
        addGestureRecognizer(swipe)
    }

    @available(*, unavailable) required init?(coder _: NSCoder) { fatalError("init(coder:)") }

    func show(_ new: ViewerPages<Viewed>) {
        guard new.pages != pages else { return }
        // 넘기는 도중에 목록이 바뀌어도 보던 장이 그대로 있다.
        let near = Int(place.rounded())
        let isSame = pages.indices.contains(near) && pages[near].id == new.seen?.id
        let between = isSame ? place - place.rounded() : 0
        // 미끄러지던 곳의 번호는 옛 목록의 것이다. 보던 장에서 멈춘다.
        let isGliding = glide != nil
        glide?.stop()
        glide = nil
        pages = new.pages
        put(at: CGFloat(new.current) + between)
        if isGliding { glide(to: new.current) } else { settleIfStill() }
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

    var looking: PhotoZoom? { current?.looking }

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
        if !span.contains(near) || isNearEnd || span.upperBound > pages.count || span.count < min(pages.count, reach) {
            span = max(near - reach, 0)..<max(min(near + reach + 1, pages.count), 0)
        }
        isPlacing = true
        scroll.contentSize = CGSize(width: step * CGFloat(span.count), height: bounds.height)
        scroll.contentOffset.x = (place - CGFloat(span.lowerBound)) * step
        isPlacing = false
        placePages()
    }

    private func placePages() {
        let near = Int(place.rounded())
        var kept: Set<Viewed.ID> = []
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
        report()
    }

    /// 지금 장의 그림이 어떤지 바뀌었을 때만 알린다.
    private func report() {
        let loading = current?.loading ?? .ready
        guard loading != self.loading else { return }
        self.loading = loading
        onLoading(loading)
    }

    private func newPage() -> PhotoPageView {
        let view = PhotoPageView(pictures: pictures)
        view.onTap = { [weak self] in self?.onTap() }
        view.onLoading = { [weak self] in self?.report() }
        scroll.addSubview(view)
        return view
    }

    /// 미끄러지는 동안 큰 사진에 손이 닿으면 스크롤처럼 그 자리에서 멈춘다.
    private func catchGlide() {
        guard glide != nil else { return }
        glide?.stop()
        glide = nil
        snap()
    }

    // MARK: 쓸어 닫기

    /// 아래로 쓸어 닫는 것은 시스템의 전환이 맡지만, 첫 움직임이 한 번에 크게 오면 시스템의 인식기가 물러난다.
    /// 빠르게 쓸거나 앱이 한 프레임을 놓쳤을 때다(iOS 26.5 시뮬레이터). 물러난 뒤에만 앱이 받아 닫는다. 손을 떼기 전에 닫힌다.
    @objc private func swipedDown() { onClose() }

    override func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
        !(gesture is UISwipeGestureRecognizer) || current?.isZoomed != true
    }

    /// 시스템의 인식기는 이 화면을 품은 뷰에 있다.
    func gestureRecognizer(_: UIGestureRecognizer, shouldRequireFailureOf other: UIGestureRecognizer) -> Bool {
        guard let holder = other.view, other is UIPanGestureRecognizer else { return false }
        return holder !== self && isDescendant(of: holder)
    }

    // MARK: 멈춘 장

    /// 지나가는 장은 크게 읽지 않는다. 멈춘 한 장만 화면 크기로 읽고 iCloud 에서 받는다.
    private func settleIfStill() {
        guard bounds.width > 0, glide == nil, !scroll.isDragging, !scroll.isDecelerating, place == place.rounded() else { return }
        for view in views.values { view.isCurrent = view === current }
        if let restoredZoom, let current {
            self.restoredZoom = nil
            current.place(at: restoredZoom)
        }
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

/// 손이 닿은 것만 알리고 물러난다. 인식한 손짓이 있으면 시스템이 쓸어 닫기를 시작하지 않는다.
private final class TouchDown: UIGestureRecognizer {
    var onTouch: () -> Void = {}

    override func touchesBegan(_: Set<UITouch>, with _: UIEvent) {
        onTouch()
        state = .failed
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
