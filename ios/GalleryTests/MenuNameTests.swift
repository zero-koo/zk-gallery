import Testing
import UIKit

@testable import Gallery

struct MenuNameTests {
    private let names = ["Photos", "Calendar", "Map", "Albums"]

    @Test func keepsTheChosenSizeWhenThereIsRoom() {
        #expect(MenuName.font(for: names, in: 200, largest: 12)?.pointSize == 12)
    }

    @Test func shrinksUntilTheLongestNameFits() {
        #expect(MenuName.font(for: names, in: width(of: "Calendar", at: 15), largest: 40)?.pointSize == 15)
    }

    @Test func leavesTheNamesOutBelowNinePoints() {
        let smallest = width(of: "Calendar", at: 9)

        #expect(MenuName.font(for: names, in: smallest, largest: 12)?.pointSize == 9)
        #expect(MenuName.font(for: names, in: smallest - 1, largest: 12) == nil)
    }

    private func width(of name: String, at size: CGFloat) -> CGFloat {
        (name as NSString).size(withAttributes: [.font: UIFont.systemFont(ofSize: size, weight: .bold)]).width
    }
}
