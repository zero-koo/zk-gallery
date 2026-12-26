import UIKit

/// 보고 있는 사진의 그림이 어떤지.
enum PhotoLoading: Equatable {
    case ready
    /// iCloud 에서 받은 만큼.
    case receiving(Double)
    case notReceived
    case broken
}

/// 키워 보던 곳. 사진의 크기로 나눈 자리라 창의 크기가 달라져도 같은 곳이다.
nonisolated struct PhotoZoom: Codable, Equatable {
    var scale: CGFloat = 1
    /// 화면의 가운데에 있던 곳.
    var x: CGFloat = 0.5
    var y: CGFloat = 0.5
}

/// 사진 한 장. 벌리고, 두 번 누르고, 커진 사진을 끄는 움직임은 시스템의 스크롤이 맡는다.
final class PhotoPageView: UIView, UIScrollViewDelegate {
    var onTap: () -> Void = {}
    var onLoading: () -> Void = {}
    /// 멈춰서 보고 있는 장. 화면 크기로 읽고 iCloud 에서 받는다.
    var isCurrent = false {
        didSet { if isCurrent != oldValue { currentChanged() } }
    }

    var isZoomed: Bool { zoom.zoomScale > 1 }

    private let pictures: any PhotoPictures
    private let zoom = UIScrollView()
    private let content = UIView()
    private let whole = UIImageView()
    /// 크게 볼 때 보이는 곳만 원본으로 읽은 그림.
    private let sharp = UIImageView()
    private var photo: (any ViewedPhoto)?
    private var loads: Task<Void, Never>?
    private var sharpens: Task<Void, Never>?
    /// 사진이 바뀌어 지금 그림이 옛것이다.
    private var isStale = true
    /// 화면 크기의 그림과 크게 볼 곳을 iCloud 에서 받은 만큼. 받는 중이 아니면 nil 이다.
    private var wholeReceived: Double?
    private var sharpReceived: Double?
    /// 원본을 받지 못했다. 다시 시도하거나 다른 장에 갔다 오기 전에는 받으려 하지 않는다.
    private var hasFailed = false
    private var isBroken = false

    var loading: PhotoLoading {
        if hasFailed { return .notReceived }
        if let part = sharpReceived ?? wholeReceived { return .receiving(part) }
        return isBroken ? .broken : .ready
    }

    /// 양옆의 사진을 읽는 긴 변.
    private static let neighborSide: CGFloat = 1024
    /// 이보다 크게 보면 화면 크기로 줄인 그림으로는 모자란다.
    private static let sharpFrom: CGFloat = 2
    private static let doubleTap: CGFloat = 3
    private static let atLeast: CGFloat = 4

    init(pictures: any PhotoPictures) {
        self.pictures = pictures
        super.init(frame: .zero)
        zoom.delegate = self
        zoom.showsHorizontalScrollIndicator = false
        zoom.showsVerticalScrollIndicator = false
        zoom.contentInsetAdjustmentBehavior = .never
        content.clipsToBounds = true
        whole.contentMode = .scaleAspectFill
        addSubview(zoom)
        zoom.addSubview(content)
        content.addSubview(whole)
        content.addSubview(sharp)

        let double = UITapGestureRecognizer(target: self, action: #selector(doubleTapped))
        double.numberOfTapsRequired = 2
        let single = UITapGestureRecognizer(target: self, action: #selector(tapped))
        single.require(toFail: double)
        addGestureRecognizer(double)
        addGestureRecognizer(single)

        isAccessibilityElement = true
        accessibilityTraits = .image
    }

    @available(*, unavailable) required init?(coder _: NSCoder) { fatalError("init(coder:)") }

    func show<Viewed: ViewedPhoto>(_ photo: Viewed) {
        guard photo != self.photo as? Viewed else { return }
        let isResized = photo.size != self.photo?.size
        let isEdited = photo.modified != self.photo?.modified || photo.id != self.photo?.id
        self.photo = photo
        accessibilityLabel = String(localized: photo.spokenName)
        if isResized { place(at: PhotoZoom()) }
        if isEdited {
            isStale = true
            load()
            sharpen()
        }
    }

    func retry() {
        hasFailed = false
        load()
        sharpen()
    }

    func stop() {
        loads?.cancel()
        sharpens?.cancel()
    }

    private func currentChanged() {
        hasFailed = false
        if !isCurrent {
            zoom.setZoomScale(1, animated: false)
            clearSharp()
        }
        load()
    }

    // MARK: 읽기

    private var pixels: CGFloat { traitCollection.displayScale }

    private func load() {
        loads?.cancel()
        wholeReceived = nil
        isBroken = false
        onLoading()
        guard let photo, bounds.width > 0 else { return }
        let side = Self.neighborSide
        let size = isCurrent ? CGSize(width: bounds.width * pixels, height: bounds.height * pixels) : CGSize(width: side, height: side)
        let isCurrent = isCurrent
        loads = Task {
            var smaller: UIImage?
            for await step in pictures.image(of: photo.id, LargeImage(size: size, mayDownload: isCurrent && !hasFailed)) {
                if Task.isCancelled { return }
                switch step {
                case .image(let image):
                    // 먼저 온 흐린 그림이 보이던 선명한 그림을 덮지 않게 한다.
                    if let shown = whole.image, image.size.width < shown.size.width {
                        smaller = image
                    } else {
                        whole.image = image
                        isStale = false
                        smaller = nil
                    }
                case .receiving(let part): wholeReceived = part
                // 양옆은 받으려 하지 않았다.
                case .notReceived: hasFailed = isCurrent
                case .broken: isBroken = whole.image == nil
                }
                onLoading()
            }
            if Task.isCancelled { return }
            // 사진 앱에서 잘라 작아진 사진이다.
            if isStale, let smaller {
                whole.image = smaller
                isStale = false
            }
            wholeReceived = nil
            onLoading()
        }
    }

    /// 보이는 곳만 원본으로 읽는다. 움직이는 동안은 읽지 않는다.
    private func sharpen() {
        sharpens?.cancel()
        sharpReceived = nil
        onLoading()
        guard isCurrent, let photo, zoom.zoomScale > Self.sharpFrom else { return clearSharp() }
        let fitted = content.bounds
        let seen = convert(bounds, to: content).intersection(fitted)
        guard !seen.isEmpty else { return }
        let part = CGRect(
            x: seen.minX / fitted.width, y: seen.minY / fitted.height,
            width: seen.width / fitted.width, height: seen.height / fitted.height
        )
        let scale = zoom.zoomScale * pixels
        let size = CGSize(width: (seen.width * scale).rounded(.up), height: (seen.height * scale).rounded(.up))
        sharpens = Task {
            try? await Task.sleep(for: .milliseconds(150))
            if Task.isCancelled { return }
            if pictures.isShortOfMemory { sharp.image = nil }
            for await step in pictures.image(of: photo.id, LargeImage(size: size, part: part, mayDownload: !hasFailed)) {
                if Task.isCancelled { return }
                switch step {
                case .image(let image):
                    sharp.image = image
                    sharp.frame = seen
                case .receiving(let part): sharpReceived = part
                case .notReceived: hasFailed = true
                // 화면 크기로 읽은 그림이 있으니 그대로 둔다.
                case .broken: break
                }
                onLoading()
            }
            if Task.isCancelled { return }
            sharpReceived = nil
            onLoading()
        }
    }

    private func clearSharp() {
        sharpens?.cancel()
        sharpReceived = nil
        onLoading()
        sharp.image = nil
    }

    // MARK: 놓기

    override func layoutSubviews() {
        super.layoutSubviews()
        guard zoom.frame != bounds, bounds.width > 0 else { return }
        let isFirst = zoom.frame.isEmpty
        place(at: looking)
        // 화면을 돌리면 보일 크기가 달라진다.
        if isFirst || isCurrent { load() }
    }

    /// 지금 키워 보는 곳.
    var looking: PhotoZoom {
        let size = content.bounds.size
        guard size.width > 0, size.height > 0 else { return PhotoZoom() }
        let middle = content.convert(CGPoint(x: zoom.bounds.midX, y: zoom.bounds.midY), from: zoom)
        return PhotoZoom(scale: zoom.zoomScale, x: middle.x / size.width, y: middle.y / size.height)
    }

    /// 화면의 가운데에 있던 곳이 다시 가운데에 오게 놓는다.
    func place(at looking: PhotoZoom) {
        guard let photo, bounds.width > 0, photo.size.width > 0, photo.size.height > 0 else { return }
        let fit = min(bounds.width / photo.size.width, bounds.height / photo.size.height)
        let size = CGSize(width: photo.size.width * fit, height: photo.size.height * fit)
        zoom.minimumZoomScale = 1
        zoom.zoomScale = 1
        zoom.frame = bounds
        content.frame = CGRect(origin: .zero, size: size)
        whole.frame = content.bounds
        zoom.contentSize = size
        // 원본의 한 점이 화면의 한 점이 될 때까지 키운다.
        zoom.maximumZoomScale = max(Self.atLeast, 1 / (fit * pixels))
        clearSharp()
        zoom.zoomScale = min(looking.scale, zoom.maximumZoomScale)
        centerContent()
        if zoom.zoomScale > 1 {
            let shown = CGSize(width: size.width * zoom.zoomScale, height: size.height * zoom.zoomScale)
            zoom.contentOffset = CGPoint(
                x: offset(looking.x * shown.width, in: shown.width, room: bounds.width),
                y: offset(looking.y * shown.height, in: shown.height, room: bounds.height)
            )
            sharpen()
        }
    }

    /// 사진이 화면보다 작으면 가운데에, 크면 가장자리가 화면 안으로 들어오지 않게.
    private func offset(_ middle: CGFloat, in length: CGFloat, room: CGFloat) -> CGFloat {
        length <= room ? (length - room) / 2 : min(max(middle - room / 2, 0), length - room)
    }

    private func centerContent() {
        let side = max((bounds.width - zoom.contentSize.width) / 2, 0)
        let top = max((bounds.height - zoom.contentSize.height) / 2, 0)
        zoom.contentInset = UIEdgeInsets(top: top, left: side, bottom: top, right: side)
    }

    // MARK: 손짓

    func viewForZooming(in _: UIScrollView) -> UIView? { content }

    func scrollViewDidZoom(_: UIScrollView) { centerContent() }

    func scrollViewDidEndZooming(_: UIScrollView, with _: UIView?, atScale _: CGFloat) { sharpen() }

    func scrollViewDidEndDragging(_: UIScrollView, willDecelerate: Bool) {
        if !willDecelerate { sharpen() }
    }

    func scrollViewDidEndDecelerating(_: UIScrollView) { sharpen() }

    @objc private func tapped() { onTap() }

    @objc private func doubleTapped(_ tap: UITapGestureRecognizer) {
        guard zoom.zoomScale <= 1 else { return zoom.setZoomScale(1, animated: true) }
        let at = tap.location(in: content)
        let size = CGSize(width: bounds.width / Self.doubleTap, height: bounds.height / Self.doubleTap)
        zoom.zoom(to: CGRect(x: at.x - size.width / 2, y: at.y - size.height / 2, width: size.width, height: size.height), animated: true)
    }

    override func accessibilityActivate() -> Bool {
        onTap()
        return true
    }
}
