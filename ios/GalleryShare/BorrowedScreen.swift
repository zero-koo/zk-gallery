import SwiftUI

/// 다른 앱에서 연 사진을 보는 전체 화면. 넘기고 키우고 닫기만 한다.
struct BorrowedScreen: View {
    let model: BorrowedPhotos
    let onClose: () -> Void
    @State private var showsBars = true
    /// 부른 앱이 뒤로 갔다. 확장에는 scenePhase 가 오지 않는다.
    @State private var isAway = false
    @Environment(\.isSceneCaptured) private var isCaptured
    /// 단추는 기기의 테마를 따른다.
    @Environment(\.colorScheme) private var theme

    var body: some View {
        ZStack {
            Color.black
            if model.pages.pages.isEmpty {
                Guide(message: .noBorrowedPhotos, background: .clear)
            } else {
                BorrowedPager(model: model) { withAnimation(.easeInOut(duration: 0.2)) { showsBars.toggle() } }
                    .accessibilityHint(Text(showsBars ? .hideButtons : .showButtons))
                status
            }
        }
        .ignoresSafeArea()
        .overlay(alignment: .top) {
            if showsBars || model.pages.pages.isEmpty { bars.environment(\.colorScheme, theme).transition(.opacity) }
        }
        .overlay { if isCaptured { CapturedCover(name: .close, symbol: "xmark", onBack: onClose) } }
        .overlay { if isAway { Color.black.ignoresSafeArea() } }
        // 바탕이 늘 검어서 그 위의 안내가 희어야 한다.
        .environment(\.colorScheme, .dark)
        .onReceive(NotificationCenter.default.publisher(for: .NSExtensionHostDidEnterBackground)) { _ in isAway = true }
        .onReceive(NotificationCenter.default.publisher(for: .NSExtensionHostWillEnterForeground)) { _ in isAway = false }
    }

    @ViewBuilder private var status: some View {
        switch model.loading {
        case .ready, .notReceived: EmptyView()
        case .receiving:
            ProgressView()
                .controlSize(.large)
                .accessibilityLabel(Text(.openingPhoto))
        case .broken:
            VStack(spacing: 12) {
                Image(systemName: "photo.badge.exclamationmark")
                    .font(.system(size: 44))
                Text(.photoBroken)
                    .textRole(.bodyLarge)
                    .multilineTextAlignment(.center)
            }
            .foregroundStyle(.onSurfaceVariant)
            .padding(.horizontal, 16)
            .accessibilityElement(children: .combine)
            .allowsHitTesting(false)
            .announced(.photoBroken, for: model.pages.seen?.id)
        }
    }

    private var bars: some View {
        VStack(spacing: 12) {
            HStack {
                RoundGlassButton(name: .close, symbol: "xmark", size: 52, action: onClose)
                Spacer()
                if model.pages.pages.count > 1 { count }
            }
            .containerCornerOffset(.leading, sizeToFit: true)
            if model.left > 0 {
                Text(.notPhotos(model.left))
                    .textRole(.bodyMedium)
                    .foregroundStyle(.onSurface)
                    .padding(.horizontal, 20)
                    .padding(.vertical, 12)
                    .glassEffect(.regular, in: .rect(cornerRadius: 24))
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .dynamicTypeSize(...DynamicTypeSize.accessibility3)
    }

    /// 몇 번째 사진인지. 화면 낭독기로는 여기서 넘긴다.
    private var count: some View {
        let (seen, all) = (model.pages.current + 1, model.pages.pages.count)
        return Text(.pageCount(seen, all))
            .textRole(.titleMedium)
            .monospacedDigit()
            .foregroundStyle(.onSurface)
            .padding(.horizontal, 20)
            .frame(minHeight: 52)
            .glassEffect(.regular, in: .capsule)
            .contentShape(.capsule)
            .accessibilityElement()
            .accessibilityLabel(Text(.photos))
            .accessibilityValue(Text(.pageCountSpoken(seen, all)))
            .accessibilityAdjustableAction { direction in
                model.pager?.glide(to: model.pages.current + (direction == .increment ? 1 : -1))
            }
    }
}

private struct BorrowedPager: UIViewRepresentable {
    let model: BorrowedPhotos
    let onTap: () -> Void

    func makeUIView(context _: Context) -> PhotoPagerView<BorrowedPhoto> {
        let view = PhotoPagerView<BorrowedPhoto>(pictures: model)
        view.onMove = { [weak model] in model?.move(to: $0) }
        view.onLoading = { [weak model] in model?.loading = $0 }
        model.pager = view
        return view
    }

    func updateUIView(_ view: PhotoPagerView<BorrowedPhoto>, context _: Context) {
        view.onTap = onTap
        view.show(model.pages)
    }
}
