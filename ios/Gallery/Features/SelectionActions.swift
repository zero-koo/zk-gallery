import SwiftUI

/// 고르는 동안 메뉴의 자리에 뜨는 할 일과 알림.
struct SelectionActions: View {
    let selection: Selection
    let library: any PhotoLibrary
    private var sharing: Sharing { selection.sharing }

    var body: some View {
        VStack(spacing: 12) {
            Group {
                if let progress = sharing.progress {
                    ReceivingBubble(
                        name: progress.isFromCloud ? .receivingOriginal : .preparingToShare, part: progress.part, onCancel: sharing.stop
                    )
                }
                if let notice = selection.notice { NoticeBubble(notice: notice) { selection.hide(notice) } }
            }
            .padding(.horizontal, 16)
            if selection.chosen?.isEmpty == false {
                PhotoActionBar(
                    isFavorite: selection.isFavorite,
                    sharing: sharing,
                    // 할 수 없는 사진은 누른 뒤에 빼고 알린다.
                    abilities: PhotoAbilities(canFavorite: true, canDelete: true),
                    onShare: selection.share,
                    onSetFavorite: { isFavorite in Task { await selection.setFavorite(isFavorite) } },
                    onAddToAlbum: { selection.adding = PhotosToAdd(photos: selection.chosenInOrder) },
                    onDelete: { Task { await selection.delete() } }
                )
                .transition(.opacity)
            }
        }
        .padding(.bottom, GlassMenu.margin)
        .animation(.default, value: selection.chosen?.isEmpty)
        .animation(.default, value: selection.notice)
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
        .addToAlbumSheet(Bindable(selection).adding, library: library, onDone: selection.tell)
        .alert(
            Text(.originalsNotReceived(sharing.incomplete?.missing ?? 0)),
            // 단추가 답한다. 여기서도 답하면 나머지를 보내기 전에 지울 수 있다.
            isPresented: Binding(get: { sharing.incomplete != nil }, set: { _ in })
        ) {
            Button(action: sharing.sendRest) { Text(.shareTheRest(sharing.incomplete?.files.urls.count ?? 0)) }
            Button(role: .cancel, action: sharing.stop) { Text(.cancel) }
        }
    }
}

extension View {
    /// 격자의 위쪽 막대에 고르기를 시작하고 끝내는 단추를 둔다. 고르는 동안에는 뒤로 가지 않는다.
    func selectionBar(_ selection: Selection, canStart: Bool) -> some View {
        navigationBarBackButtonHidden(selection.isOn)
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
