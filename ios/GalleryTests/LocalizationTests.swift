import Foundation
import Testing

@testable import Gallery

struct LocalizationTests {
    private nonisolated static let translated = ["ko", "ja", "zh-Hant", "es"]

    @Test func appIsInFiveLanguages() {
        #expect(Set(Bundle.main.localizations).subtracting(["Base"]) == Set(Self.translated + ["en"]))
    }

    @Test(arguments: translated) func everyStringIsTranslated(into language: String) throws {
        let translation = try strings(in: language)
        let english = try strings(in: "en")

        #expect(!translation.isEmpty)
        #expect(Set(translation.keys) == Set(english.keys))
        for (key, text) in english {
            #expect(specifiers(in: translation[key]) == specifiers(in: text), "\(key)")
        }
        // 영어는 카탈로그의 원본 언어라, 빠지면 Xcode 가 열쇠의 이름을 글로 넣는다.
        #expect(english.filter { $0.key == $0.value as? String }.isEmpty)
    }

    /// 「1.000.000 de fotos」의 자리. 빠져도 빌드는 되고 백만 장에서야 틀린다.
    @Test func spanishPluralsHaveMany() throws {
        let plurals = try strings(in: "es").values.flatMap(plurals)
        #expect(!plurals.isEmpty)
        #expect(plurals.allSatisfy { $0["one"] != nil && $0["many"] != nil && $0["other"] != nil })
    }

    @Test(arguments: [
        ("zh-Hant-TW", "zh-Hant"), ("zh-Hant-HK", "zh-Hant"), ("zh-Hant-MO", "zh-Hant"), ("zh-Hans-CN", "en"),
        ("ja-JP", "ja"), ("es-ES", "es"), ("es-MX", "es"), ("fr-FR", "en"),
    ]) func deviceLanguage(_ device: String, shows language: String) throws {
        // iOS 도 맞는 언어가 없으면 개발 언어로 보인다.
        let languages = [try #require(Bundle.main.developmentLocalization)] + Bundle.main.localizations
        #expect(Bundle.preferredLocalizations(from: languages, forPreferences: [device]).first == language)
    }

    @Test(arguments: [("es_ES", "Enero de 2026"), ("ja_JP", "2026年1月")])
    func titleDateStartsWithCapital(locale: String, title: String) throws {
        let january = try #require(DateComponents(calendar: .current, year: 2026, month: 1, day: 14).date)
        #expect(january.formatted(.title.year().month(.wide).locale(Locale(identifier: locale))) == title)
    }

    /// 글에 끼워 넣는 것(`%lld`, `%1$@`). 복수형은 모든 꼴의 것을 모은다.
    private func specifiers(in text: Any?) -> Set<String> {
        if let text = text as? String { return Set(text.matches(of: /%(\d+\$)?(@|lld)/).map { String($0.output.0) }) }
        return (text as? [String: Any] ?? [:]).values.reduce(into: []) { $0.formUnion(specifiers(in: $1)) }
    }

    private func plurals(in text: Any) -> [[String: Any]] {
        guard let text = text as? [String: Any] else { return [] }
        return text["NSStringFormatSpecTypeKey"] == nil ? text.values.flatMap(plurals) : [text]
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
