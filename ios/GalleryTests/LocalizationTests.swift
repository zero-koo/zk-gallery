import Foundation
import Testing

struct LocalizationTests {
    @Test func koreanAndEnglishHaveTheSameStrings() throws {
        let korean = try keys(in: "ko")
        let english = try keys(in: "en")

        #expect(!korean.isEmpty)
        #expect(korean == english)
    }

    // 복수형이 있는 글은 .strings 가 아니라 .stringsdict 로 나뉘어 들어간다.
    private func keys(in language: String) throws -> Set<String> {
        let directory = try #require(Bundle.main.url(forResource: language, withExtension: "lproj"))
        let files = try FileManager.default.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil)
        return try files.filter { ["strings", "stringsdict"].contains($0.pathExtension) }
            .reduce(into: []) { keys, file in
                let table = try #require(NSDictionary(contentsOf: file) as? [String: Any])
                keys.formUnion(table.keys)
            }
    }
}
