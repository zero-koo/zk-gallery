import SwiftUI

struct AboutScreen: View {
    private let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""

    var body: some View {
        GroupList(title: .about) {
            Section {
                GroupRow(name: Text(verbatim: "zk-gallery"), detail: Text(.version(version)))
                NavigationLink(value: Page.privacy) { GroupRow(.privacy, .privacyDetail) }
                NavigationLink(value: Page.licenses) { GroupRow(.openSourceLicenses, .openSourceLicensesDetail) }
            }
        }
    }
}

/// 앱이 실제로 하는 일만 적는다. 하는 일을 바꾸면 글도 바꾼다.
struct PrivacyScreen: View {
    private let parts: [(title: LocalizedStringResource, detail: LocalizedStringResource)] = [
        (.privacyPromise, .privacyPromiseDetail),
        (.privacyKept, .privacyKeptDetail),
        (.privacyLibrary, .privacyLibraryDetail),
        (.privacyMap, .privacyMapDetail),
        (.privacyPermission, .privacyPermissionDetail),
        (.privacySharing, .privacySharingDetail),
        (.crashLog, .privacyCrashLogDetail),
        (.privacyCapture, .privacyCaptureDetail),
        (.privacyOutside, .privacyOutsideDetail),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                ForEach(Array(parts.enumerated()), id: \.offset) { _, part in
                    VStack(alignment: .leading, spacing: 8) {
                        GroupTitle(part.title)
                        Text(part.detail)
                            .textRole(.bodyMedium)
                            .foregroundStyle(.onSurface)
                    }
                }
            }
            .frame(maxWidth: 640, alignment: .leading)
            .padding(16)
            .frame(maxWidth: .infinity)
        }
        .background(.surface)
        .navigationTitle(Text(.privacy))
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// 남의 것은 글꼴 하나뿐이다. 라이브러리를 더하면 함께 적는다.
struct LicenseScreen: View {
    /// 파일은 80자에서 줄을 바꿔 두었다. 좁은 화면에서 들쭉날쭉하지 않게 문장을 잇고 꾸미는 줄은 뺀다.
    private let paragraphs =
        Bundle.main.path(forResource: "barlow-ofl", ofType: "txt")
        .flatMap(FileManager.default.contents(atPath:))
        .map {
            String(decoding: $0, as: UTF8.self)
                .replacingOccurrences(of: "-{20,}\n", with: "", options: .regularExpression)
                .replacingOccurrences(of: "(.{45}) ?\n(?=.)", with: "$1 ", options: .regularExpression)
                .components(separatedBy: "\n\n")
        } ?? []

    var body: some View {
        LongText(paragraphs: paragraphs, spacing: 16) {
            GroupRow(name: Text(verbatim: "Barlow Semi Condensed"), detail: Text(.barlowUse))
        }
        .background(.surface)
        .navigationTitle(Text(.openSourceLicenses))
        .navigationBarTitleDisplayMode(.inline)
    }
}
