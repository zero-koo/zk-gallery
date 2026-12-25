import Foundation
import Testing

struct LocalizationTests {
    @Test func everyStringIsInKoreanAndEnglish() throws {
        let korean = try strings(in: "ko")
        let english = try strings(in: "en")

        #expect(!korean.isEmpty)
        #expect(Set(korean.keys) == Set(english.keys))
        // 영어는 카탈로그의 원본 언어라, 빠지면 Xcode 가 열쇠의 이름을 글로 넣는다.
        #expect(english.filter { $0.key == $0.value as? String }.isEmpty)
    }

    // 복수형이 있는 글은 .strings 가 아니라 .stringsdict 로 나뉘어 들어간다.
    private func strings(in language: String) throws -> [String: Any] {
        let directory = try #require(Bundle.main.url(forResource: language, withExtension: "lproj"))
        let files = try FileManager.default.contentsOfDirectory(at: directory, includingPropertiesForKeys: nil)
        return try files.filter { ["strings", "stringsdict"].contains($0.pathExtension) }
            .reduce(into: [:]) { strings, file in
                let table = try #require(NSDictionary(contentsOf: file) as? [String: Any])
                strings.merge(table) { _, new in new }
            }
    }
}
