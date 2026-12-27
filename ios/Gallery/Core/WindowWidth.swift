import SwiftUI

extension EnvironmentValues {
    /// 펼친 폴드와 같은 배치를 쓸 만큼 넓은 창인지. 기기의 종류나 크기 등급이 아니라 너비로 정한다.
    @Entry var isWideWindow = false
    /// 창의 위쪽 끝에서 제목의 막대까지. 상태 표시줄의 자리다.
    @Entry var statusHeight: CGFloat = 0
}

extension View {
    /// 창을 채우는 화면에 붙인다. 그 안의 화면이 [isWideWindow] 를 읽는다.
    func readsWindowWidth() -> some View { modifier(WindowWidth()) }
}

private struct WindowWidth: ViewModifier {
    @State private var isWide = false

    func body(content: Content) -> some View {
        content
            .environment(\.isWideWindow, isWide)
            .onGeometryChange(for: Bool.self) {
                $0.size.width + $0.safeAreaInsets.leading + $0.safeAreaInsets.trailing >= Columns.wideWindow
            } action: {
                isWide = $0
            }
    }
}
