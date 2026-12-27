import Foundation
import Testing

@testable import Gallery

/// 규칙은 docs/adr/0032 에 있고 안드로이드의 `TagPathTest` 와 같은 경우를 본다.
struct TagPathTests {
    private func text(_ typed: String) -> String? {
        if case .usable(let path) = TagPath.read(typed) { path.text } else { nil }
    }

    @Test(arguments: [
        ("#with/family", "with/family"), ("with/family", "with/family"), (" # with / family ", "with/family"),
        ("/with//family/", "with/family"), ("제주\n 여행/첫째\u{A0}날", "제주 여행/첫째 날"), ("제\u{200B}주", "제주"),
        ("👨‍👩‍👧/2026", "👨‍👩‍👧/2026"),
    ]) func dropsTheMarkAndExtraSlashesAndBlanks(typed: String, name: String) {
        #expect(text(typed) == name)
    }

    @Test(arguments: ["", "  ", "#", "/", " # / / "]) func nothingToNameIsEmpty(typed: String) {
        #expect(TagPath.read(typed) == .empty)
    }

    @Test(arguments: ["#a #b", "a#b", "with/#family"]) func allowsTheMarkOnlyAtTheFront(typed: String) {
        #expect(TagPath.read(typed) == .markInside)
    }

    @Test func countsTheLengthOfTheWholeNameInCodePoints() {
        let longest = String(repeating: "가", count: 100)
        #expect(text(longest) == longest)
        #expect(TagPath.read(longest + "가") == .tooLong)
        #expect(TagPath.read(String(repeating: "가", count: 50) + "/" + String(repeating: "나", count: 50)) == .tooLong)
        #expect(text(String(repeating: "🌊", count: 100)) != nil)
    }

    @Test func letterCaseAndSplitHangulDoNotMakeAnotherTag() {
        #expect(TagPath("With/Family").key == TagPath("with/family").key)
        #expect(TagPath("ΟΔΟΣ").key == TagPath("οδος").key)
        let split = "가족/제주".decomposedStringWithCanonicalMapping
        #expect(Array(TagPath(split).text.unicodeScalars) == Array("가족/제주".unicodeScalars))
    }

    @Test func onlyWholeNamesCountAsBeingUnderATag() {
        #expect(TagPath("with/family").isUnder(TagPath("With")))
        #expect(TagPath("with/family/2026").isUnder(TagPath("with")))
        #expect(!TagPath("without").isUnder(TagPath("with")))
        #expect(!TagPath("with").isUnder(TagPath("with")))
        #expect(!TagPath("with").isUnder(TagPath("with/family")))
    }

    @Test func lowerTagsFollowTheirUpperTagEvenWhenAnotherNameSortsBetweenThem() {
        let sorted = ["with", "with friends", "with/family", "with/art", "without", "가족", "with/family/2026"].map { TagPath($0) }.sorted()
        #expect(
            sorted.map(\.text).filter { $0 != "가족" }
                == ["with", "with/art", "with/family", "with/family/2026", "with friends", "without"])
    }

    /// 터키어의 ı 와 i 는 대문자가 섞이지만 다른 태그다.
    @Test func lettersThatOnlyLookAlikeInUpperCaseDoNotMixUpTheLevels() throws {
        let sorted = ["kır/b", "kir/a", "kis", "kır", "kir"].map { TagPath($0) }.sorted()
        for lower in ["kır/b", "kir/a"].map({ TagPath($0) }) {
            let place = try #require(sorted.firstIndex(of: lower))
            #expect(sorted[place - 1] == lower.parent)
        }
    }

    @Test(arguments: [("#With/", true), ("/with//Family/", true), ("fam", true), ("work", false)])
    func searchingIgnoresWhatNamingIgnores(typed: String, isFound: Bool) {
        #expect(TagPath.search(typed)?(TagPath("with/family")) == isFound)
    }

    @Test(arguments: ["", " # ", "/"]) func hasNothingToSearchFor(typed: String) {
        #expect(TagPath.search(typed) == nil)
    }
}

extension TagPath {
    /// 쓸 수 있는 이름만 받는다.
    nonisolated init(_ typed: String) {
        guard case .usable(let path) = TagPath.read(typed) else { preconditionFailure("쓸 수 없는 이름") }
        self = path
    }
}
