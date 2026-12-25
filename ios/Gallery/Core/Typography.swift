import SwiftUI

/// 글자의 역할. 값과 쓰는 곳은 DESIGN.md 에 있다. 크기는 Dynamic Type 을, 줄 높이는 시스템을 따른다.
enum TextRole {
    case headlineLarge, headlineSmall, titleLarge, titleMedium, bodyLarge, bodyMedium, labelLarge, labelMedium

    fileprivate var size: CGFloat {
        switch self {
        case .headlineLarge: 30
        case .headlineSmall: 22
        case .titleLarge: 20
        case .titleMedium, .bodyLarge: 16
        case .bodyMedium, .labelLarge: 14
        case .labelMedium: 12
        }
    }

    fileprivate var weight: Font.Weight {
        switch self {
        case .headlineLarge, .headlineSmall: .heavy
        case .titleLarge, .titleMedium: .bold
        case .labelLarge, .labelMedium: .semibold
        case .bodyLarge, .bodyMedium: .regular
        }
    }

    fileprivate var textStyle: Font.TextStyle {
        switch self {
        case .headlineLarge: .title
        case .headlineSmall: .title2
        case .titleLarge: .title3
        case .titleMedium, .bodyLarge: .callout
        case .bodyMedium, .labelLarge: .subheadline
        case .labelMedium: .caption
        }
    }

    /// 글자 크기에 대한 비율.
    fileprivate var tracking: CGFloat {
        switch self {
        case .headlineLarge, .headlineSmall: -0.03
        default: 0
        }
    }
}

extension View {
    func textRole(_ role: TextRole) -> some View {
        modifier(TextRoleModifier(role: role))
    }
}

extension Font {
    /// 날짜의 숫자의 글꼴. 글꼴에 0 부터 9 까지만 있다.
    static let dateNumberName = "BarlowSemiCondensed-SemiBold"

    static func dateNumber(size: CGFloat) -> Font {
        .custom(dateNumberName, size: size, relativeTo: .body)
    }
}

private struct TextRoleModifier: ViewModifier {
    let role: TextRole
    @ScaledMetric private var size: CGFloat

    init(role: TextRole) {
        self.role = role
        _size = ScaledMetric(wrappedValue: role.size, relativeTo: role.textStyle)
    }

    func body(content: Content) -> some View {
        content
            .font(.system(size: size, weight: role.weight))
            .tracking(size * role.tracking)
    }
}
