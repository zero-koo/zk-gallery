import SwiftUI

/// 격자에서 연 사진을 검은 바탕에 크게 본다. 아래로 쓸어 닫는 것과 칸에서 커지는 것은 시스템의 전환이다.
struct ViewerScreen: View {
    let model: ViewerModel
    /// 격자의 칸이 든 곳.
    let cellSpace: Namespace.ID
    /// 앱의 테마. 단추와 판이 따른다.
    let theme: ColorScheme
    @State private var showsBars = true
    @State private var showsInfo = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.isSceneCaptured) private var isCaptured
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ZStack {
            Color.black
            PhotoPager(model: model) { withAnimation(.easeInOut(duration: 0.2)) { showsBars.toggle() } }
                .accessibilityHint(Text(showsBars ? .hideButtons : .showButtons))
            if model.seen == nil { gone }
        }
        .ignoresSafeArea()
        .overlay { ViewerStatus(model: model).environment(\.colorScheme, theme) }
        .overlay {
            // 없어진 사진에는 누를 그림이 없어 단추를 다시 부를 수 없다.
            if showsBars || model.seen == nil {
                ViewerBars(model: model, onBack: { dismiss() }, onInfo: { showsInfo = true })
                    .environment(\.colorScheme, theme)
                    .transition(.opacity)
            }
        }
        .overlay { if isCaptured { captured } }
        // 뒤로 간 다음 iOS 가 앱을 전환하는 화면에 둘 그림을 찍는다.
        .overlay { if scenePhase == .background { Color.black.ignoresSafeArea() } }
        .statusBarHidden(!showsBars && !isCaptured)
        .persistentSystemOverlays(showsBars ? .automatic : .hidden)
        // 바탕이 늘 검어서 그 위의 안내와 시스템 막대의 글이 희어야 한다.
        .preferredColorScheme(.dark)
        .navigationTransition(.zoom(sourceID: model.seenID ?? "", in: cellSpace))
        .sheet(isPresented: $showsInfo) {
            if let id = model.seenID { PhotoInfoSheet(photo: id, library: model.library).preferredColorScheme(theme) }
        }
        .sheet(item: Bindable(model).shared) { file in
            ShareSheet(url: file.url)
                .presentationDetents([.medium, .large])
                .preferredColorScheme(theme)
                .overlay { if scenePhase == .background { Color.black.ignoresSafeArea() } }
                .onDisappear { ViewerModel.remove(file.url) }
        }
        .onChange(of: isCaptured) { if isCaptured { model.closeShare() } }
        .task(id: model.seenID) { await model.readAbilities() }
        .onChange(of: model.isEmpty) { if model.isEmpty { dismiss() } }
        .onDisappear { model.cancelShare() }
    }

    private var gone: some View {
        // 안내 위에서도 옆으로 넘긴다.
        Guide(message: .photoGone, background: .clear).allowsHitTesting(false)
    }

    /// 녹화하거나 공유하는 화면에 사진이 나가지 않게 모두 덮는다.
    private var captured: some View {
        ZStack(alignment: .topLeading) {
            Color.black.ignoresSafeArea()
            Guide(message: .hiddenWhileCaptured, background: .clear)
            RoundGlassButton(name: .back, symbol: "chevron.backward", size: ViewerBars.topHeight) { dismiss() }
                .padding(.horizontal, 16)
                .padding(.top, 4)
        }
        .accessibilityAddTraits(.isModal)
    }
}

/// 사진 위에 뜨는 진행과 알림. 단추를 숨겨도 남는다.
private struct ViewerStatus: View {
    @Environment(\.hidesByItself) private var hidesByItself
    let model: ViewerModel

    var body: some View {
        VStack(spacing: 12) {
            Spacer()
            if model.loading == .broken {
                Image(systemName: "photo.badge.exclamationmark")
                    .font(.system(size: 44))
                    .foregroundStyle(.onSurfaceVariant)
                    .accessibilityLabel(Text(.photoBroken))
                Spacer()
            }
            if let received {
                HStack(spacing: 10) {
                    // 시스템의 둥근 진행 표시는 받은 만큼을 보이지 않는다.
                    Circle()
                        .stroke(.onSurface.opacity(0.25), lineWidth: 3)
                        .overlay {
                            Circle().trim(from: 0, to: received).stroke(.onSurface, style: .init(lineWidth: 3, lineCap: .round))
                                .rotationEffect(.degrees(-90))
                        }
                        .frame(width: 20, height: 20)
                    Text(.receivingOriginal)
                        .textRole(.titleMedium)
                }
                .modifier(Bubble())
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(.receivingOriginal))
                .accessibilityValue(Text(received, format: .percent.precision(.fractionLength(0))))
            } else if model.loading == .notReceived {
                HStack(spacing: 14) {
                    Text(.originalNotReceived)
                        .textRole(.titleMedium)
                    Button {
                        model.pager?.retry()
                    } label: {
                        Text(.tryAgain)
                            .textRole(.titleMedium)
                            .foregroundStyle(.accent)
                            .frame(minHeight: 48)
                            .contentShape(.rect)
                    }
                    .buttonStyle(.plain)
                }
                .modifier(Bubble())
            }
            if let notice = model.notice {
                Text(notice.text)
                    .textRole(.titleMedium)
                    .modifier(Bubble())
                    .task(id: notice) {
                        AccessibilityNotification.Announcement(String(localized: notice.text)).post()
                        guard hidesByItself else { return }
                        try? await Task.sleep(for: .seconds(3))
                        if !Task.isCancelled { model.hide(notice) }
                    }
            }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, ViewerBars.bottomRoom)
        .animation(.default, value: model.notice)
        .dynamicTypeSize(...DynamicTypeSize.accessibility3)
    }

    private var received: Double? {
        if let sharing = model.sharing { return sharing }
        if case .receiving(let part) = model.loading { return part }
        return nil
    }

    private struct Bubble: ViewModifier {
        func body(content: Content) -> some View {
            content
                .multilineTextAlignment(.center)
                .foregroundStyle(.onSurface)
                .padding(.horizontal, 20)
                .padding(.vertical, 6)
                .frame(minHeight: 48)
                .glassEffect(.regular, in: .rect(cornerRadius: 24))
        }
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let url: URL

    func makeUIViewController(context _: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: [url], applicationActivities: nil)
    }

    func updateUIViewController(_: UIActivityViewController, context _: Context) {}
}
