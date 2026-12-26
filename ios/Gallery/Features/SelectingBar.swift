import SwiftUI

extension View {
    /// 격자가 있는 화면의 위쪽 막대. 고르는 동안에는 [title] 대신 고른 장수와 닫기가 있고, 뒤로 가지 않는다.
    func selectingBar(_ selection: Selection, title: Text, canStart: Bool) -> some View {
        navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? title)
            .navigationBarBackButtonHidden(selection.isOn)
            // 기본값은 어두운 사진이 밑에 오면 라이트에서도 막대를 회색으로, 글을 흰색으로 바꾼다.
            .scrollEdgeEffectStyle(.hard, for: .top)
            .toolbar {
                if selection.isOn {
                    ToolbarItem(placement: .topBarLeading) {
                        Button(action: selection.end) { Label(String(localized: .endSelection), systemImage: "xmark") }
                    }
                } else if canStart {
                    ToolbarItem(placement: .topBarTrailing) { Button(action: selection.start) { Text(.select) } }
                }
            }
    }
}
