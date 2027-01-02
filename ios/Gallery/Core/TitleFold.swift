import SwiftUI

/// 큰 제목이 있는 화면의 내용. [content] 는 제목이 접힐 때까지 남은 높이를 받는다. 접혀 있으면 0 이다.
/// 시스템은 이만큼 넘겨야 제목을 접는다. 덜 넘기면 제목을 편 채 흐리고 내용만 올린다(iOS 26.5).
/// 제목 아래에 붙이는 줄은 이 안에 둔다. 밖에 두면 그 높이까지 제목으로 센다.
struct TitleFold<Content: View>: View {
    @ViewBuilder let content: (CGFloat) -> Content
    @Environment(\.statusHeight) private var statusHeight
    /// 큰 제목이 접힌 막대의 높이. 글자의 크기와 기기가 달라도 같다(iOS 26.5).
    private let foldedBar: CGFloat = 54

    var body: some View {
        GeometryReader { screen in
            content(max(screen.safeAreaInsets.top - statusHeight - foldedBar, 0))
        }
    }
}
