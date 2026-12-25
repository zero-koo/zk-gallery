import SwiftUI
import Testing
import UIKit

@testable import Gallery

struct DesignTests {
    private static let onBackground: [ColorResource] = [.onSurface, .onSurfaceVariant, .accent, .tertiary, .error]
    private static let backgrounds: [ColorResource] = [.surface, .surfaceContainerLow, .surfaceContainer, .surfaceContainerHigh]

    @Test(arguments: [UIUserInterfaceStyle.light, .dark]) func textIsReadableOnEveryBackground(style: UIUserInterfaceStyle) {
        let pairs =
            Self.backgrounds.flatMap { back in Self.onBackground.map { ($0, back) } }
            + [(.onSecondaryContainer, .secondaryContainer), (.onPrimary, .accent)]
        for (text, back) in pairs {
            #expect(contrast(text, back, style) >= 4.5, "\(text) \(back)")
        }
    }

    @Test func theDateFontHasEveryDigit() throws {
        let font = try #require(UIFont(name: Font.dateNumberName, size: 18))
        let digits = Array("0123456789".utf16)
        var glyphs = [CGGlyph](repeating: 0, count: digits.count)

        #expect(CTFontGetGlyphsForCharacters(font, digits, &glyphs, digits.count))
    }

    private func contrast(_ one: ColorResource, _ other: ColorResource, _ style: UIUserInterfaceStyle) -> CGFloat {
        let light = [one, other].map { luminance(UIColor(resource: $0).resolvedColor(with: UITraitCollection(userInterfaceStyle: style))) }
        return (light.max()! + 0.05) / (light.min()! + 0.05)
    }

    private func luminance(_ color: UIColor) -> CGFloat {
        var (red, green, blue) = (CGFloat(0), CGFloat(0), CGFloat(0))
        color.getRed(&red, green: &green, blue: &blue, alpha: nil)
        let linear = [red, green, blue].map { $0 <= 0.04045 ? $0 / 12.92 : pow(($0 + 0.055) / 1.055, 2.4) }
        return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]
    }
}
