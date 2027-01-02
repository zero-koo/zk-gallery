import SwiftUI

/// 달력에서 누른 날의 사진.
struct DayScreen: View {
    let day: Day
    /// 아직 읽지 못했으면 nil 이다.
    let calendar: PhotoCalendar?
    let library: any PhotoLibrary
    let selection: Selection
    /// 전체 화면으로 보고 있는 사진.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        content
            .background(.surface)
            .navigationTitle(selection.chosen.map { Text(.selectedCount($0.count)) } ?? Text(verbatim: name))
            .scrollEdgeEffectStyle(.hard, for: .top)
            .selectionBar(selection, canStart: photos?.photos.isEmpty == false)
    }

    private var photos: PhotosByDay? { calendar?.photos(on: day) }

    private var name: String {
        calendar.map { day.start(in: $0.calendar) }?.formatted(date: .long, time: .omitted) ?? ""
    }

    @ViewBuilder private var content: some View {
        if let photos {
            if photos.photos.isEmpty {
                Guide(message: .noPhotosLeft, action: .init(name: .back) { dismiss() })
            } else {
                TitleFold { fold in
                    PhotoGrid(
                        photos: photos, library: library, selection: selection, seenMonth: nil, opened: opened,
                        cellSpace: cellSpace, keptPlace: keptPlace, fold: fold, onOpen: onOpen
                    )
                }
            }
        } else {
            Color(.surface)
        }
    }
}
