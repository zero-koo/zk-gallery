import SwiftUI

/// 앨범 하나의 격자. 고칠 수 있는 내 앨범이면 이름, 표지, 든 사진을 바꾸고 지운다.
struct AlbumScreen: View {
    let id: Album.ID
    let library: any PhotoLibrary
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void
    let onPickCover: () -> Void
    let onShowPhotos: () -> Void
    @Environment(AlbumStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var seenMonth: Date?
    @State private var isNaming = false
    @State private var isRemoving = false

    private var contents: AlbumStore.Opened? { store.opened?.id == id ? store.opened : nil }
    private var album: Album? { contents?.album ?? store.albums?.first { $0.id == id } }

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? album?.shownName ?? Text(verbatim: ""))
            .navigationSubtitle(seenMonth.flatMap { contents?.photos?.name(ofMonth: $0) } ?? Text(verbatim: ""))
            .selectionBar(selection, canStart: hasPhotos)
            .toolbar { if let abilities = album?.abilities { menu(abilities) } }
            .navigationBarTitleDisplayMode(.inline)
            .scrollEdgeEffectStyle(.hard, for: .top)
            .albumNameAlert(isPresented: $isNaming, title: .rename, confirm: .save, name: album?.name ?? "") { name in
                Task { await store.rename(id, to: name) }
            }
            .removeFromAlbumAlert(isPresented: $isRemoving, count: selection.chosen?.count ?? 0) {
                Task { await selection.removeFromAlbum { await store.remove($0, from: id) } }
            }
            .onChange(of: contents?.isGone, initial: true) { if contents?.isGone == true { dismiss() } }
    }

    @ViewBuilder private var content: some View {
        if let photos = contents?.photos {
            if !photos.photos.isEmpty {
                PhotoGrid(
                    photos: photos, library: library, selection: selection, seenMonth: $seenMonth, opened: opened,
                    cellSpace: cellSpace, keptPlace: keptPlace, onOpen: onOpen
                )
            } else if album?.kind == .mine {
                Guide(message: .albumEmpty, action: .init(name: .showPhotos, run: onShowPhotos))
            } else {
                Guide(message: .noPhotosLeft, action: .init(name: .back) { dismiss() })
            }
        } else {
            Color(.surface)
        }
    }

    @ToolbarContentBuilder private func menu(_ abilities: AlbumAbilities) -> some ToolbarContent {
        if selection.isOn {
            if abilities.canRemove, selection.chosen?.isEmpty == false {
                ToolbarItem(placement: .topBarTrailing) {
                    MoreMenu { Button(action: { isRemoving = true }, label: { Text(.removeFromAlbum) }) }
                }
            }
        } else if album?.kind == .mine, abilities.canRename || abilities.canDelete || hasPhotos {
            ToolbarItem(placement: .topBarTrailing) {
                MoreMenu(name: .manageAlbum) {
                    if abilities.canRename { Button(action: { isNaming = true }, label: { Text(.rename) }) }
                    if hasPhotos { Button(action: onPickCover) { Text(.pickCover) } }
                    if abilities.canDelete {
                        Button(role: .destructive, action: { Task { await store.delete(id) } }, label: { Text(.deleteAlbum) })
                    }
                }
            }
        }
    }

    private var hasPhotos: Bool { contents?.photos?.photos.isEmpty == false }
}

/// 위쪽 막대에서 펼치는 할 일.
private struct MoreMenu<Items: View>: View {
    var name: LocalizedStringResource = .more
    @ViewBuilder let items: Items

    var body: some View {
        Menu {
            items
        } label: {
            Label(String(localized: name), systemImage: "ellipsis")
        }
    }
}

/// 내 앨범의 격자에서 누른 사진을 표지로 정하고 돌아간다.
struct CoverScreen: View {
    let id: Album.ID
    let library: any PhotoLibrary
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    @Environment(AlbumStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var seenMonth: Date?

    private var contents: AlbumStore.Opened? { store.opened?.id == id ? store.opened : nil }

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(Text(.pickCover))
            .navigationBarTitleDisplayMode(.inline)
            .scrollEdgeEffectStyle(.hard, for: .top)
            .onChange(of: contents?.isGone) { if contents?.isGone == true { dismiss() } }
    }

    @ViewBuilder private var content: some View {
        if let photos = contents?.photos {
            if photos.photos.isEmpty {
                Guide(message: .noPhotosLeft, action: .init(name: .back) { dismiss() })
            } else {
                PhotoGrid(
                    photos: photos, library: library, selection: nil, seenMonth: $seenMonth, opened: nil,
                    cellSpace: cellSpace, keptPlace: keptPlace, onOpen: choose
                )
                .safeAreaBar(edge: .top) { howTo }
            }
        } else {
            Color(.surface)
        }
    }

    private var howTo: some View {
        let isChosen = contents?.album?.hasChosenCover == true
        return HStack(spacing: 4) {
            Text(isChosen ? .coverChosen : .coverAutomatic)
                .textRole(.bodyMedium)
                .foregroundStyle(.onSurfaceVariant)
            if isChosen {
                Button {
                    choose(nil)
                } label: {
                    Text(.coverBackToAutomatic)
                        .textRole(.labelLarge)
                        .frame(minWidth: 48, minHeight: 48, alignment: .leading)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .foregroundStyle(.onSurface)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
        .padding(.horizontal, 16)
        .padding(.bottom, 8)
    }

    private func choose(_ photo: Photo.ID?) {
        Task { await store.chooseCover(photo, for: id) }
        dismiss()
    }
}
