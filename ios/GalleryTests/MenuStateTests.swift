import Testing

@testable import Gallery

struct MenuStateTests {
    @Test func aMoreScreenLeavesNoTabSelectedAndKeepsWhereItWasOpened() {
        var menu = MenuState()
        menu.go(to: .calendar)
        menu.more = .settings

        #expect(menu.selectedTab == nil)

        menu.more = nil
        #expect(menu.selectedTab == .calendar)
    }

    @Test(arguments: MenuTab.allCases) func pickingATabClosesTheMoreScreen(tab: MenuTab) {
        var menu = MenuState()
        menu.more = .trash

        menu.go(to: tab)

        #expect(menu.more == nil)
        #expect(menu.selectedTab == tab)
    }

    @Test func openingTheSameMoreScreenAgainLeavesThePageInside() {
        var menu = MenuState()
        menu.more = .about
        menu.pages.append(.privacy)
        #expect(menu.more == .about)

        menu.more = .about

        #expect(menu.pages == [.more(.about)])
    }
}
