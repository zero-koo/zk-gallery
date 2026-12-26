import SwiftUI

/// 녹화하거나 공유하는 화면에 사진이 나가지 않게 모두 덮는다.
struct CapturedCover: View {
    var name = LocalizedStringResource.back
    let symbol: String
    let onBack: () -> Void

    var body: some View {
        ZStack(alignment: .topLeading) {
            Color.black.ignoresSafeArea()
            Guide(message: .hiddenWhileCaptured, background: .clear)
                .announced(.hiddenWhileCaptured)
            RoundGlassButton(name: name, symbol: symbol, size: 52, action: onBack)
                .containerCornerOffset(.leading)
                .padding(.horizontal, 16)
                .padding(.top, 4)
        }
        .accessibilityAddTraits(.isModal)
    }
}
