import MapKit
import SwiftUI

/// 지도 위의 핀이 가리키는 묶음.
final class Pin: NSObject, MKAnnotation {
    @objc dynamic var coordinate: CLLocationCoordinate2D
    var cluster: PlaceCluster
    var isChosen = false

    init(_ cluster: PlaceCluster, at coordinate: CLLocationCoordinate2D) {
        self.cluster = cluster
        self.coordinate = coordinate
    }
}

/// 물방울 모양의 핀. 둥근 사진, 흰 테두리, 오른쪽 위의 장수다. 고른 핀은 테두리와 장수가 파랗다.
/// 흰 물체라서 라이트와 다크에서 같다.
final class PinView: MKAnnotationView {
    static let largest: CGFloat = 96
    private static let border: CGFloat = 3.5
    /// 그림자와 장수가 들어갈 둘레.
    private static let margin: CGFloat = 14
    private static let light = UITraitCollection(userInterfaceStyle: .light)
    private static let blue = UIColor(resource: .accent).resolvedColor(with: light)
    private static let black = UIColor(resource: .secondaryContainer).resolvedColor(with: light)

    private let drop = CAShapeLayer()
    private let photo = UIImageView()
    private let badge = UILabel()
    private var loading: Task<Void, Never>?

    override init(annotation: (any MKAnnotation)?, reuseIdentifier: String?) {
        super.init(annotation: annotation, reuseIdentifier: reuseIdentifier)
        displayPriority = .required
        drop.shadowColor = UIColor(red: 8 / 255, green: 16 / 255, blue: 36 / 255, alpha: 1).cgColor
        drop.shadowOpacity = 0.33
        drop.shadowRadius = 3.5
        drop.shadowOffset = CGSize(width: 0, height: 3)
        layer.addSublayer(drop)
        photo.backgroundColor = UIColor(red: 235 / 255, green: 239 / 255, blue: 246 / 255, alpha: 1)
        photo.contentMode = .scaleAspectFill
        photo.clipsToBounds = true
        addSubview(photo)
        badge.textColor = .white
        badge.textAlignment = .center
        badge.layer.borderColor = UIColor.white.cgColor
        badge.layer.borderWidth = 2
        badge.clipsToBounds = true
        badge.isAccessibilityElement = false
        addSubview(badge)
        isAccessibilityElement = true
        accessibilityTraits = .button
    }

    @available(*, unavailable) required init?(coder _: NSCoder) { fatalError() }

    override func prepareForReuse() {
        super.prepareForReuse()
        loading?.cancel()
        photo.image = nil
    }

    func show(_ pin: Pin) {
        let count = pin.cluster.count
        let radius = Self.diameter(count: count, isChosen: pin.isChosen) / 2
        let middle = CGPoint(x: Self.margin + radius, y: Self.margin + radius)
        let corner = 8 * radius / (Self.largest / 2)
        let tip = middle.y + radius * 2.squareRoot() - corner * (2.squareRoot() - 1)
        UIView.performWithoutAnimation {
            bounds.size = CGSize(width: middle.x * 2, height: tip + Self.margin)
            centerOffset = CGPoint(x: 0, y: bounds.height / 2 - tip)
            let path = Self.dropPath(middle: middle, radius: radius, corner: corner)
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            drop.path = path
            drop.shadowPath = path
            drop.fillColor = (pin.isChosen ? Self.blue : .white).cgColor
            CATransaction.commit()
            photo.frame = CGRect(origin: middle, size: .zero).insetBy(dx: Self.border - radius, dy: Self.border - radius)
            photo.layer.cornerRadius = photo.frame.width / 2
            write(count, beside: CGPoint(x: middle.x + radius * 0.73, y: middle.y - radius * 0.78), isChosen: pin.isChosen)
        }
        zPriority = .init(rawValue: pin.isChosen ? 1000 : min(Float(count), 999))
        accessibilityLabel = String(localized: .cluster(count))
        accessibilityTraits = pin.isChosen ? [.button, .selected] : .button
    }

    /// 새 그림이 올 때까지 앞의 그림을 둔다.
    func load(_ images: AsyncStream<UIImage>, onLoad: @escaping (UIImage) -> Void) {
        loading?.cancel()
        loading = Task { [weak self] in
            for await image in images {
                self?.photo.image = image
                onLoad(image)
            }
        }
    }

    func wear(_ image: UIImage) {
        loading?.cancel()
        photo.image = image
    }

    /// 그림자의 자리까지 눌리면 옆의 핀을 가린다.
    override func point(inside point: CGPoint, with _: UIEvent?) -> Bool {
        drop.path?.contains(point) == true || badge.frame.contains(point)
    }

    private func write(_ count: Int, beside point: CGPoint, isChosen: Bool) {
        badge.isHidden = count == 1
        // 핀은 글자를 따라 커지지 않으므로 장수도 조금만 커진다.
        let scale = min(max(UIFontMetrics.default.scaledValue(for: 1), 1), 1.3)
        badge.font = UIFont(name: Font.dateNumberName, size: 16 * scale)
        badge.text = count.formatted()
        badge.backgroundColor = isChosen ? Self.blue : Self.black
        let height = 26 * scale
        let width = max(badge.intrinsicContentSize.width + 18, height)
        // 자리가 많은 장수는 핀 밖으로 나가지 않게 왼쪽으로 민다.
        badge.frame = CGRect(x: min(point.x - width / 2, bounds.width - width), y: point.y - height / 2, width: width, height: height)
        badge.layer.cornerRadius = height / 2
    }

    /// 장수가 많을수록 조금 크다. 고른 것은 한 장이어도 크다.
    private static func diameter(count: Int, isChosen: Bool) -> CGFloat {
        let size = min(54 + 3 * (CGFloat(count).squareRoot() - 1), largest)
        return isChosen ? max(size, 86) : size
    }

    private static func dropPath(middle: CGPoint, radius: CGFloat, corner: CGFloat) -> CGPath {
        let path = CGMutablePath()
        path.addArc(center: middle, radius: radius, startAngle: .pi * 0.75, endAngle: .pi * 2.25, clockwise: false)
        let side = radius / 2.squareRoot()
        path.addArc(
            tangent1End: CGPoint(x: middle.x, y: middle.y + radius * 2.squareRoot()),
            tangent2End: CGPoint(x: middle.x - side, y: middle.y + side), radius: corner)
        path.closeSubpath()
        return path
    }
}
