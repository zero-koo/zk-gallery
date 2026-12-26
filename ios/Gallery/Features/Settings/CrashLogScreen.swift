import SwiftUI

/// 보이는 글이 곧 공유하는 글이다. 공유를 눌러야만 밖으로 나간다.
struct CrashLogScreen: View {
    let crashLog: CrashLog

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(Text(.crashLog))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if let text = crashLog.text {
                    ShareLink(item: text) { Label(String(localized: .share), systemImage: "square.and.arrow.up") }
                }
            }
    }

    @ViewBuilder private var content: some View {
        if let text = crashLog.text {
            LongText(paragraphs: text.components(separatedBy: "\n"), spacing: 4) {
                Text(.crashLogContents)
                    .textRole(.bodyMedium)
                    .foregroundStyle(.onSurfaceVariant)
                    .padding(.bottom, 12)
            }
        } else {
            Guide(message: .noCrashLog)
        }
    }
}

/// 길어서 보이는 줄만 그리는 글. 한 덩어리로 그리면 화면 여럿보다 긴 글은 그려지지 않는다.
struct LongText<Header: View>: View {
    let paragraphs: [String]
    let spacing: CGFloat
    @ViewBuilder let header: Header

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: spacing) {
                header
                ForEach(Array(paragraphs.enumerated()), id: \.offset) { _, paragraph in
                    Text(verbatim: paragraph)
                        .textRole(.bodyMedium)
                        .foregroundStyle(.onSurface)
                }
            }
            .frame(maxWidth: 640, alignment: .leading)
            .padding(16)
            .frame(maxWidth: .infinity)
        }
    }
}
