import SwiftUI

/// 격자의 칸 하나. 넘기는 동안 바뀌지 않은 칸은 다시 그리지 않게 견줄 수 있다.
struct PhotoCell: View, Equatable {
    let photo: Photo
    let side: CGFloat
    let corners: DayCorners
    let library: any PhotoLibrary
    /// 고르는 중이 아니면 nil 이다.
    let isChosen: Bool?
    @State private var thumbnail: UIImage?
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let request = Request(photo: photo.id, modified: photo.modified, side: Int((side * displayScale).rounded(.up)))
        return Color(.surfaceContainer)
            .overlay {
                if let thumbnail {
                    Image(uiImage: thumbnail).resizable().scaledToFill()
                }
            }
            .overlay(alignment: .bottomLeading) { if photo.isFavorite { star } }
            .clipShape(.rect(cornerRadius: isChosen == true ? (isSmall ? 10 : 16) : 0))
            .padding(isChosen == true ? (isSmall ? 4 : 8) : 0)
            .background { if isChosen == true { Color.accentColor.opacity(0.22) } }
            .overlay(alignment: .topTrailing) { if let isChosen { mark(isChosen) } }
            .frame(width: side, height: side)
            .clipShape(corners.shape)
            .animation(.easeOut(duration: 0.15), value: isChosen)
            .accessibilityElement()
            .accessibilityLabel(Text(photo.spokenName))
            .accessibilityAddTraits(isChosen == true ? [.isImage, .isSelected] : .isImage)
            .task(id: request) {
                for await image in library.thumbnails(of: request.photo, side: request.side) {
                    thumbnail = image
                }
            }
    }

    private var isSmall: Bool { side < 52 }

    private func mark(_ isChosen: Bool) -> some View {
        let size: CGFloat = isSmall ? 18 : 26
        return Circle()
            .fill(isChosen ? AnyShapeStyle(.accent) : AnyShapeStyle(.black.opacity(0.3)))
            .strokeBorder(.white, lineWidth: isChosen ? 0 : 1.5)
            .overlay {
                if isChosen {
                    Image(systemName: "checkmark").font(.system(size: size / 2, weight: .bold)).foregroundStyle(.onPrimary)
                }
            }
            .frame(width: size, height: size)
            .padding(isSmall ? 4 : 7)
    }

    /// 사진의 밝기를 알 수 없으므로 별의 둘레만 어둡게 하고 밖으로 갈수록 옅어진다.
    private var star: some View {
        Image(systemName: "star.fill")
            .resizable()
            .scaledToFit()
            .foregroundStyle(.white)
            .frame(width: 18, height: 18)
            .padding(8)
            .background {
                RadialGradient(
                    stops: [.init(color: .black.opacity(0.6), location: 0.4), .init(color: .clear, location: 1)],
                    center: .center, startRadius: 0, endRadius: 17
                )
            }
    }

    private struct Request: Equatable {
        let photo: Photo.ID
        let modified: Date?
        let side: Int
    }

    nonisolated static func == (one: Self, other: Self) -> Bool {
        one.photo == other.photo && one.side == other.side && one.corners == other.corners && one.isChosen == other.isChosen
    }
}

extension Photo {
    /// 화면 낭독기가 읽는 글.
    var spokenName: LocalizedStringResource {
        let date = taken.formatted(date: .long, time: .omitted)
        return isFavorite ? .favoritePhotoTakenOn(date) : .photoTakenOn(date)
    }
}

/// 하루의 덩어리에서 바깥 모서리에 놓인 칸만 둥글다. 마지막 줄이 다 차지 않으면 그 끝은 각지다.
nonisolated struct DayCorners: Equatable {
    let topLeading: Bool
    let topTrailing: Bool
    let bottomLeading: Bool
    let bottomTrailing: Bool

    init(index: Int, count: Int, columns: Int) {
        topLeading = index == 0
        topTrailing = index == columns - 1
        bottomLeading = index == (count - 1) / columns * columns
        bottomTrailing = index == count - 1 && count % columns == 0
    }

    var shape: UnevenRoundedRectangle {
        func radius(_ isOuter: Bool) -> CGFloat { isOuter ? 24 : 0 }
        return UnevenRoundedRectangle(
            topLeadingRadius: radius(topLeading),
            bottomLeadingRadius: radius(bottomLeading),
            bottomTrailingRadius: radius(bottomTrailing),
            topTrailingRadius: radius(topTrailing)
        )
    }
}
