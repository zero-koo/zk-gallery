import SwiftUI

/// 격자에서 연 사진을 검은 바탕에 크게 본다. 칸에서 커지는 것과 아래로 쓸어 닫는 것은 시스템의 전환이고, 전환이 놓친 쓸기만 앱이 받는다.
struct ViewerScreen: View {
    let model: ViewerModel
    /// 격자의 칸이 든 곳.
    let cellSpace: Namespace.ID
    /// 앱의 테마. 단추와 판이 따른다.
    let theme: ColorScheme
    @State private var showsBars = true
    @State private var showsInfo = false
    @State private var adding: PhotosToAdd?
    @State private var isRemoving = false
    @Environment(AlbumStore.self) private var albums
    @Environment(\.dismiss) private var dismiss
    @Environment(\.isSceneCaptured) private var isCaptured
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ZStack {
            Color.black
            PhotoPager(model: model, onTap: { withAnimation(.easeInOut(duration: 0.2)) { showsBars.toggle() } }, onClose: { dismiss() })
                .accessibilityHint(Text(showsBars ? .hideButtons : .showButtons))
            if model.seen == nil { gone }
        }
        .ignoresSafeArea()
        .overlay { ViewerStatus(model: model).environment(\.colorScheme, theme) }
        .overlay {
            // 없어진 사진에는 누를 그림이 없어 단추를 다시 부를 수 없다.
            if showsBars || model.seen == nil {
                ViewerBars(
                    model: model, onBack: { dismiss() }, onInfo: { showsInfo = true },
                    onAddToAlbum: { adding = model.seenID.map { PhotosToAdd(photos: [$0]) } },
                    onRemoveFromAlbum: editableAlbum == nil ? nil : { isRemoving = true }
                )
                .environment(\.colorScheme, theme)
                .transition(.opacity)
            }
        }
        .overlay { if isCaptured { CapturedCover(symbol: "chevron.backward", onBack: { dismiss() }) } }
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
        .addToAlbumSheet($adding, library: model.library, theme: theme, onDone: model.tell)
        .removeFromAlbumAlert(isPresented: $isRemoving, count: 1) {
            guard let album = editableAlbum else { return }
            Task { await model.removeFromAlbum { await albums.remove($0, from: album) } }
        }
        .sheet(item: Bindable(model.sharing).ready) { files in
            ShareSheet(files: files)
                .preferredColorScheme(theme)
                .overlay { if scenePhase == .background { Color.black.ignoresSafeArea() } }
        }
        // 사진의 작은 그림이 든 공유 판은 가리는 화면보다 위에 뜬다.
        .onChange(of: isCaptured) { if isCaptured { model.sharing.stop() } }
        .task(id: model.seenID) { await model.readAbilities() }
        .onChange(of: model.isEmpty) { if model.isEmpty { dismiss() } }
        .onDisappear { model.sharing.stop() }
    }

    /// 이 사진을 연 앨범. 사진을 뺄 수 없으면 nil 이다.
    private var editableAlbum: Album.ID? {
        guard let id = model.album, albums.opened?.id == id, albums.opened?.album?.abilities.canRemove == true else {
            return nil
        }
        return id
    }

    private var gone: some View {
        // 안내 위에서도 옆으로 넘긴다.
        Guide(message: .photoGone, background: .clear).allowsHitTesting(false)
    }
}

/// 사진 위에 뜨는 진행과 알림. 단추를 숨겨도 남는다.
private struct ViewerStatus: View {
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
            if let progress = model.sharing.progress {
                ReceivingBubble(name: progress.isFromCloud ? .receivingOriginal : .preparingToShare, part: progress.part)
            } else if case .receiving(let part) = model.loading {
                ReceivingBubble(name: .receivingOriginal, part: part)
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
                .modifier(GlassBubble())
            }
            if let notice = model.notice { NoticeBubble(notice: notice) { model.hide(notice) } }
        }
        .padding(.horizontal, 16)
        .padding(.bottom, ViewerBars.bottomRoom)
        .animation(.default, value: model.notice)
        .dynamicTypeSize(...DynamicTypeSize.accessibility3)
    }
}
