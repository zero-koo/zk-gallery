import Foundation

/// 태그의 이름. 위의 태그부터 놓고 빗금으로 잇는다. 규칙과 까닭은 docs/adr/0032 에 있다.
/// 기록에 남기지 않는다.
nonisolated struct TagPath: Equatable, Sendable {
    let names: [String]
    /// 같은 태그인지는 이것으로 견준다.
    let key: String

    /// 적을 때의 한도. 위의 태그의 이름을 바꾸면 아래의 것은 이보다 길어질 수 있다.
    static let maxLength = 100
    private static let separator: Unicode.Scalar = "/"
    private static let mark: Unicode.Scalar = "#"

    private init(names: [String]) {
        self.names = names
        key = Self.joined(names).folded
    }

    /// 화면에 보이는 그대로.
    var text: String { Self.joined(names) }

    /// 위의 태그. 맨 위의 태그면 nil 이다.
    var parent: TagPath? { names.count > 1 ? TagPath(names: names.dropLast()) : nil }

    /// [other] 의 아래에 있는지. 자기 자신은 아니다.
    func isUnder(_ other: TagPath) -> Bool { key.utf8.starts(with: "\(other.key)/".utf8) }

    static func + (path: TagPath, name: String) -> TagPath { TagPath(names: path.names + [name]) }

    // MARK: 읽기

    /// 글 칸에 적은 것을 태그로 읽은 것.
    enum Typed: Equatable {
        case usable(TagPath)
        case empty
        /// 맨 앞이 아닌 곳에 # 이 있다.
        case markInside
        case tooLong
    }

    static func read(_ typed: String) -> Typed {
        let path = TagPath(names: names(in: typed))
        let letters = path.text.unicodeScalars
        if path.names.isEmpty { return .empty }
        if letters.contains(mark) { return .markInside }
        return letters.count > maxLength ? .tooLong : .usable(path)
    }

    /// [typed] 가 이름의 어디에든 들어 있는지 보는 것. [read] 처럼 앞뒤와 겹친 빗금은 뺀다. 그러고 남는 것이 없으면 nil 이다.
    static func search(_ typed: String) -> ((TagPath) -> Bool)? {
        let wanted = joined(names(in: typed)).folded
        return wanted.isEmpty ? nil : { $0.key.utf8.contains(wanted.utf8) }
    }

    private static func joined(_ names: [String]) -> String { names.joined(separator: String(separator)) }

    /// 글자(Character)가 아니라 코드 포인트로 나눈다. 뒤에 붙는 글자가 오면 빗금이 다른 글자가 된다.
    private static func names(in typed: String) -> [String] {
        var letters: [Unicode.Scalar] = []
        for letter in typed.precomposedStringWithCanonicalMapping.unicodeScalars where !letter.isInvisible {
            if !letter.isBlank { letters.append(letter) } else if letters.last != " " { letters.append(" ") }
        }
        return letters.drop { $0 == " " || $0 == mark }.split(separator: separator)
            .map { name in
                let start = name.drop { $0 == " " }
                return String(String.UnicodeScalarView(start.last == " " ? start.dropLast() : start))
            }
            .filter { !$0.isEmpty }
    }
}

nonisolated extension TagPath: Codable {
    init(from decoder: Decoder) throws {
        let text = try decoder.singleValueContainer().decode(String.self)
        self.init(names: text.unicodeScalars.split(separator: Self.separator).map { String($0) })
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(text)
    }
}

nonisolated extension TagPath: Comparable {
    /// 위의 태그 바로 뒤에 그 아래의 태그가 온다. 같은 층에서는 기기의 언어로 가나다순이다.
    static func < (one: TagPath, other: TagPath) -> Bool {
        guard let (left, right) = zip(one.names, other.names).first(where: { $0 != $1 }) else { return one.names.count < other.names.count }
        let order = left.localizedCompare(right)
        return order == .orderedSame ? left < right : order == .orderedAscending
    }
}

extension String {
    /// 기기의 언어를 따르지 않고 소문자로 바꾼다. 터키어에서는 I 가 ı 가 되어, 언어를 바꾸면 같은 태그가 둘이 된다.
    fileprivate nonisolated var folded: String { lowercased(with: Locale(identifier: "en_US_POSIX")).precomposedStringWithCanonicalMapping }
}

extension Unicode.Scalar {
    /// 너비가 없어 눈에 보이지 않는 빈칸. 남기면 똑같아 보이는 태그가 둘이 된다.
    fileprivate nonisolated var isInvisible: Bool { ["\u{200B}", "\u{2060}", "\u{FEFF}"].contains(self) }

    fileprivate nonisolated var isBlank: Bool {
        switch properties.generalCategory {
        case .spaceSeparator, .lineSeparator, .paragraphSeparator, .control: true
        default: false
        }
    }
}
