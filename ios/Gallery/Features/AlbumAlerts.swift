import SwiftUI

extension View {
    /// 앨범의 이름을 묻는다. 빈 이름으로는 끝낼 수 없다.
    func albumNameAlert(
        isPresented: Binding<Bool>, title: LocalizedStringResource, confirm: LocalizedStringResource, name: String = "",
        onConfirm: @escaping (String) -> Void
    ) -> some View {
        modifier(AlbumNameAlert(isPresented: isPresented, title: title, confirm: confirm, name: name, onConfirm: onConfirm))
    }

    /// 앨범에서 빼기 전에 사진은 남는다고 알리고 묻는다. iOS 는 앨범을 지울 때만 묻는다.
    func removeFromAlbumAlert(isPresented: Binding<Bool>, count: Int, onConfirm: @escaping () -> Void) -> some View {
        alert(Text(.removeFromAlbumQuestion(count)), isPresented: isPresented) {
            Button(action: onConfirm) { Text(.remove) }
            Button(role: .cancel) {
            } label: {
                Text(.cancel)
            }
        } message: {
            Text(.removeKeepsPhotos)
        }
    }
}

private struct AlbumNameAlert: ViewModifier {
    @Binding var isPresented: Bool
    let title: LocalizedStringResource
    let confirm: LocalizedStringResource
    let name: String
    let onConfirm: (String) -> Void
    @State private var typed = ""

    private var trimmed: String { typed.trimmingCharacters(in: .whitespacesAndNewlines) }

    func body(content: Content) -> some View {
        content
            .alert(Text(title), isPresented: $isPresented) {
                TextField(text: $typed) { Text(.albumName) }
                Button {
                    // 창은 글자를 칠 때마다 단추를 새로 만들지 않는다. 누를 때 읽어야 끝까지 친 이름이다.
                    onConfirm(trimmed)
                } label: {
                    Text(confirm)
                }
                .disabled(trimmed.isEmpty)
                Button(role: .cancel) {
                } label: {
                    Text(.cancel)
                }
            }
            .onChange(of: isPresented) { if isPresented { typed = name } }
    }
}
