import Foundation
import Testing

@testable import Gallery

/// 규칙은 docs/adr/0032 에 있고 안드로이드의 `TagRepositoryImplTest`, `TagRowsTest` 와 같은 경우를 본다.
struct TagBookTests {
    private var book = TagBook()
    /// 최근 것부터 6-1, 5-1 … 1-1.
    private let photos: [Photo] = (1...6).reversed().map { .taken(day: $0, hour: 1) }

    @discardableResult private mutating func tag(_ name: String, _ days: Int...) -> Gallery.Tag.ID {
        book.add(TagPath(name), to: Set(days.map { "\($0)-1" }))
    }

    private var counts: [String: Int] {
        Dictionary(uniqueKeysWithValues: book.counted(in: photos).map { ($0.path.text, $0.count) })
    }

    @Test mutating func aTagBringsItsUpperTagsAndAPhotoIsCountedOnceInEach() {
        tag("with/family", 1, 2)
        tag("with/friends", 2, 3)
        let with = tag("with", 3, 4)
        tag("trip", 1)
        #expect(counts == ["trip": 1, "with": 4, "with/family": 2, "with/friends": 2])
        #expect(book.photos(with: with) == ["1-1", "2-1", "3-1", "4-1"])
    }

    @Test mutating func theCoverIsTheLatestPhotoOfTheTagAndWhatIsUnderIt() {
        tag("with", 2)
        tag("with/family", 1, 5)
        #expect(book.counted(in: photos).map(\.cover?.id) == ["5-1", "5-1"])
    }

    @Test mutating func aPhotoThatCannotBeSeenIsNotCountedAndComesBackWithItsTags() {
        tag("with", 1, 2)
        #expect(book.counted(in: photos.filter { $0.id != "2-1" }).map(\.count) == [1])
        #expect(counts == ["with": 2])
    }

    @Test mutating func theSameNameInAnotherCaseOrSplitHangulIsTheSameTagSpelledAsItWasFirst() {
        let first = tag("With/가족", 1)
        #expect(tag("with/가족".decomposedStringWithCanonicalMapping, 2) == first)
        tag("WITH/Friends", 3)
        #expect(counts == ["With": 3, "With/가족": 2, "With/Friends": 1])
    }

    @Test mutating func aTagStaysWithoutPhotos() {
        let with = tag("with", 1, 2, 3)
        book.set(with, on: ["1-1", "2-1"], isOn: false)
        #expect(counts == ["with": 1])
        book.set(with, on: ["3-1"], isOn: false)
        #expect(counts == ["with": 0])
    }

    // MARK: 이름 바꾸기와 지우기

    @Test mutating func renamingTakesTheLowerTagsAlong() {
        let with = tag("with", 1)
        tag("with/family/2026", 2)
        tag("without", 3)
        book.rename(with, to: TagPath("people/together"))
        #expect(
            counts == [
                "people": 2, "people/together": 2, "people/together/family": 1, "people/together/family/2026": 1, "without": 1,
            ])
        #expect(book[with]?.path == TagPath("people/together"))
    }

    @Test mutating func renamingToATagThatExistsMergesBothAndWhatIsUnderThem() {
        let with = tag("with", 1)
        tag("with/family", 2)
        tag("with/work", 3)
        tag("People", 1, 4)
        tag("People/Family", 2, 5)
        tag("People/pets", 6)
        #expect(book.merges(with, into: TagPath("people")))
        book.rename(with, to: TagPath("people"))
        #expect(counts == ["People": 6, "People/Family": 2, "People/pets": 1, "People/work": 1])
        #expect(book[with]?.path == TagPath("People"))
    }

    @Test mutating func aTagCanBeMovedUnderItselfUpToItsUpperTagAndToAnotherCase() {
        let with = tag("with", 1)
        tag("with/old", 2)
        for name in ["with/old", "WITH", "new"] { #expect(!book.merges(with, into: TagPath(name))) }
        book.rename(with, to: TagPath("with/old"))
        #expect(counts == ["with": 2, "with/old": 2, "with/old/old": 1])
        book.rename(with, to: TagPath("with"))
        #expect(counts == ["with": 2, "with/old": 1])
        book.rename(with, to: TagPath("WITH"))
        #expect(counts == ["WITH": 2, "WITH/old": 1])
    }

    @Test mutating func deletingTakesTheLowerTagsAndLeavesTheRest() {
        let with = tag("with", 1)
        tag("with/family", 1, 2)
        tag("without", 1)
        #expect(book.lower(than: TagPath("with")).count == 1)
        book.delete(with)
        #expect(counts == ["without": 1])
        #expect(book[with] == nil)
    }

    // MARK: 담은 것

    /// iOS 를 올려 소문자로 바꾸는 표가 달라지면 따로 담은 두 태그가 같아진다.
    @Test func joinsSavedTagsThatBecameTheSame() throws {
        let saved = #"[{"id":"\#(UUID())","path":"Trip","photos":["1-1"]},{"id":"\#(UUID())","path":"trip","photos":["2-1"]}]"#
        let book = try JSONDecoder().decode(TagBook.self, from: Data(saved.utf8))
        #expect(book.inOrder.map(\.photos) == [["1-1", "2-1"]])
    }

    // MARK: 목록의 줄

    @Test mutating func listsOnlyTheOpenedLevels() {
        for name in ["a/b/c", "a/d", "e"] { tag(name) }
        let tags = book.counted(in: photos)
        func shown(_ open: String...) -> [String] {
            tags.rows(open: Set(tags.filter { open.contains($0.path.text) }.map(\.id)))
                .map { String(repeating: "-", count: $0.depth) + ($0.tag.path.names.last ?? "") + ($0.hasLower ? "+" : "") }
        }
        #expect(shown() == ["a+", "e"])
        #expect(shown("a") == ["a+", "-b+", "-d", "e"])
        #expect(shown("a", "a/b") == ["a+", "-b+", "--c", "-d", "e"])
        // 위가 접혀 있으면 아래를 펼쳤어도 보이지 않는다.
        #expect(shown("a/b") == ["a+", "e"])
    }
}
