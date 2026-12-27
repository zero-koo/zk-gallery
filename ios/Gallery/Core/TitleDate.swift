import Foundation

extension FormatStyle where Self == Date.FormatStyle {
    /// 제목처럼 홀로 선 날짜를 문자열로 만들 때 쓴다. `Text(date, format:)` 는 스스로 이렇게 쓴다. 스페인어처럼 달과 요일을 소문자로 쓰는 언어에서도 첫 글자를 크게 쓴다(「Enero de 2026」).
    static var title: Self { Date.FormatStyle(capitalizationContext: .beginningOfSentence) }
}
