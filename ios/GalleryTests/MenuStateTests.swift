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
}
