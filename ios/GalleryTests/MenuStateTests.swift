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

    @Test func aTabKeepsTheDayOpenedThere() {
        var menu = MenuState()
        menu.go(to: .calendar)
        menu.pages = [.day(day)]

        menu.go(to: .photos)
        #expect(menu.pages.isEmpty)
        menu.go(to: .calendar)
        #expect(menu.pages == [.day(day)])

        menu.go(to: .calendar)
        #expect(menu.pages.isEmpty)
    }

    @Test func aMoreScreenOpenedOnADayGoesBackToIt() {
        var menu = MenuState()
        menu.go(to: .calendar)
        menu.pages = [.day(day)]
        menu.more = .about
        menu.pages.append(.privacy)

        menu.more = .settings
        #expect(menu.pages == [.day(day), .more(.settings)])
        #expect(menu.selectedTab == nil)

        // 고른 자리가 아니므로 첫 화면까지 돌아가지 않는다.
        menu.go(to: .calendar)
        #expect(menu.pages == [.day(day)])
    }

    private let day = Day(.at(day: 3), in: .test)
}
