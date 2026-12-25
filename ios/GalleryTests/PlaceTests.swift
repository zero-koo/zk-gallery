import Testing

@testable import Gallery

struct PlaceTests {
    @Test func aMoreScreenLeavesNoTabSelectedAndKeepsWhereItWasOpened() {
        var place = Place()
        place.go(to: .calendar)
        place.more = .settings

        #expect(place.selectedTab == nil)

        place.more = nil
        #expect(place.selectedTab == .calendar)
    }

    @Test(arguments: MenuTab.allCases) func pickingATabClosesTheMoreScreen(tab: MenuTab) {
        var place = Place()
        place.more = .trash

        place.go(to: tab)

        #expect(place.more == nil)
        #expect(place.selectedTab == tab)
    }
}
