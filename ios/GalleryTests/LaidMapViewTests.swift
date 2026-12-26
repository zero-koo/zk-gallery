import MapKit
import Testing

@testable import Gallery

struct LaidMapViewTests {
    /// MapKit 은 영역을 여백 안에 맞춘다.
    @Test func showsTheWholeRectWhateverTheMargins() {
        let map = LaidMapView(frame: CGRect(x: 0, y: 0, width: 400, height: 800))
        map.insetsLayoutMarginsFromSafeArea = false
        let wanted = MKMapRect(x: 2e8, y: 1e8, width: 4e5, height: 8e5)
        for bottom in [0.0, 96, 300] {
            map.layoutMargins = UIEdgeInsets(top: 110, left: 0, bottom: bottom, right: 0)
            map.show(wanted, animated: false)
            let seen = map.wholeRect
            #expect(abs(seen.minX - wanted.minX) < 2000)
            #expect(abs(seen.minY - wanted.minY) < 2000)
            #expect(abs(seen.width - wanted.width) < 2000)
        }
    }
}
