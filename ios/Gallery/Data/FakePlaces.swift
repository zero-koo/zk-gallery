#if DEBUG
    import Foundation

    /// 가짜 사진을 찍은 곳. `-fakePlaces cities`
    enum FakePlaces: String {
        case none
        /// 도시 다섯에 몰려 있다. 가장 큰 도시가 반이다.
        case cities
        /// 4분의 1 은 한 집에, 4분의 1 은 날짜 변경선 둘레에, 나머지는 온 세계에 있다.
        case everywhere
        /// 가운데가 45pt 떨어진 묶음 둘이다. 작은 핀의 아래쪽 반이 큰 핀에 가린다.
        case close

        init(in arguments: UserDefaults) {
            let name = arguments.string(forKey: "fakePlaces") ?? Self.none.rawValue
            guard let known = Self(rawValue: name) else { preconditionFailure("fakePlaces \(name)") }
            self = known
        }

        private static let centers = [
            (37.5665, 126.978), (35.1796, 129.0756), (33.4996, 126.5312), (37.7519, 128.8761), (35.1595, 126.8526),
        ]

        /// 지도가 처음 열리는 단계 15 에서의 pt. 열한 장마다 되풀이한다. 앞의 열은 한 묶음이 되며 가운데가 북쪽으로 옮겨 간다.
        private static func closeSpot(_ index: Int) -> (east: Double, north: Double) {
            switch index % 11 {
            case 0..<4: (0, 0)
            case 4..<7: (-42, 65)
            case 7..<10: (42, 65)
            default: (0, 82)
            }
        }

        func place(_ index: Int) -> Place? {
            // 황금비를 곱하면 고르게 흩어진다. 언제 켜도 같은 자리다.
            func part(_ seed: Double) -> Double { (Double(index) * seed).truncatingRemainder(dividingBy: 1) }
            let (one, two) = (part(0.618_033_988_7) - 0.5, part(0.414_213_562_3) - 0.5)
            switch self {
            case .none: return nil
            case .cities:
                let city = Self.centers[index % 2 == 0 ? 0 : 1 + index / 2 % 4]
                return Place(latitude: city.0 + one * 0.08, longitude: city.1 + two * 0.08)
            case .everywhere:
                switch index % 4 {
                case 0: return Place(latitude: 37.5665 + one * 0.0002, longitude: 126.978 + two * 0.0002)
                case 1: return Place(latitude: -17 + one * 6, longitude: two > 0 ? 180 - two * 4 : -180 - two * 4)
                default: return Place(latitude: one * 130, longitude: two * 360)
                }
            case .close:
                let point = 360 / (PlaceClusters.world * Double(1 << 15))
                let spot = Self.closeSpot(index)
                return Place(latitude: 8 + spot.north * point * cos(8 * .pi / 180), longitude: -35 + spot.east * point)
            }
        }
    }
#endif
