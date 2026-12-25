import Testing
import UIKit

@testable import Gallery

struct MenuNameTests {
    private let names = ["Photos", "Calendar", "Map", "Albums"]

    @Test func keepsTheChosenSizeWhenThereIsRoom() {
        #expect(MenuName.size(for: names, in: 200, largest: 12) == 12)
    }

    @Test func shrinksUntilTheLongestNameFits() throws {
        let size = try #require(MenuName.size(for: names, in: 60, largest: 40))

        #expect(size < 40)
        #expect(width(of: "Calendar", at: size) <= 60)
        #expect(width(of: "Calendar", at: size + 0.5) > 60)
    }

    @Test func leavesTheNamesOutWhenTheyWouldBeTooSmall() {
        #expect(MenuName.size(for: names, in: 20, largest: 12) == nil)
    }

    private func width(of name: String, at size: CGFloat) -> CGFloat {
        (name as NSString).size(withAttributes: [.font: UIFont.systemFont(ofSize: size, weight: .bold)]).width
    }
}
