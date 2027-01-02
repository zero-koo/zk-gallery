import SwiftUI

/// 앞뒤 사진을 이은 띠. 보고 있는 사진이 늘 가운데다. 누르거나 밀면 그 사진으로 간다.
/// 자리를 따로 두지 않고 큰 사진의 자리로 놓는다. 넘기는 도중에도 큰 사진과 어긋나지 않는다.
struct Filmstrip: View {
    let model: ViewerModel
    @Environment(\.isWideWindow) private var isWide
    /// 지금까지 끈 거리. 끌기 시작한 자리를 들고 있으면, 끄는 동안 목록이 바뀔 때 그 번호가 다른 사진의 것이 된다.
    @State private var dragged: CGFloat?
    @GestureState private var isDragging = false

    static let height = photoHeight + padding * 2
    fileprivate static let photoHeight: CGFloat = 48
    private static let padding: CGFloat = 7
    private static let radius: CGFloat = 22

    var body: some View {
        let place = model.place
        let pages = model.pages.pages
        let longest: CGFloat = isWide ? 506 : 326
        let near = Int(place.rounded())
        let reach = Int((longest / FilmstripPlace.step / 2).rounded(.up))
        let shown = max(near - reach, 0)..<max(min(near + reach + 1, pages.count), max(near - reach, 0))
        ZStack {
            ForEach(shown, id: \.self) { index in
                let away = CGFloat(index) - place
                StripPhoto(page: pages[index], seen: 1 - min(abs(away), 1), library: model.library)
                    .offset(x: FilmstripPlace.center(away: away))
            }
        }
        .frame(
            maxWidth: min(longest, (FilmstripPlace.center(away: CGFloat(pages.count - 1)) + FilmstripPlace.photo / 2 + Self.padding) * 2)
        )
        .frame(height: Self.height)
        .clipShape(.rect(cornerRadius: Self.radius))
        .glassEffect(.regular, in: .rect(cornerRadius: Self.radius))
        .contentShape(.rect)
        .overlay {
            GeometryReader { strip in
                Color.clear
                    .contentShape(.rect)
                    .gesture(
                        Tap { point in
                            let x = point.x - strip.size.width / 2
                            model.pager?.glide(to: FilmstripPlace.page(at: x, place: model.place, count: pages.count))
                        }
                    )
                    .gesture(drag)
            }
        }
        .onChange(of: isDragging) {
            // 시스템이 손짓을 거두어 가면 onEnded 가 오지 않는다.
            if !isDragging, dragged != nil {
                dragged = nil
                model.pager?.glide(to: Int(model.place.rounded()))
            }
        }
        .accessibilityElement()
        .accessibilityLabel(Text(.filmstrip))
        .accessibilityValue(model.seen.map { Text($0.spokenName) } ?? Text(.photoGone))
        .accessibilityAdjustableAction { direction in
            model.pager?.glide(to: model.pages.current + (direction == .increment ? 1 : -1))
        }
    }

    private var drag: some Gesture {
        DragGesture(minimumDistance: 6)
            .updating($isDragging) { _, isDragging, _ in isDragging = true }
            .onChanged { drag in
                model.pager?.move(to: place(draggedTo: drag.translation.width))
                dragged = drag.translation.width
            }
            .onEnded { drag in
                model.pager?.glide(to: Int(place(draggedTo: drag.predictedEndTranslation.width).rounded()))
                dragged = nil
            }
    }

    private func place(draggedTo width: CGFloat) -> CGFloat {
        model.place - (width - (dragged ?? 0)) / FilmstripPlace.step
    }
}

/// 띠에 놓인 사진의 자리. 보고 있는 사진이 커서 그 옆이 더 밀린다.
nonisolated enum FilmstripPlace {
    static let photo: CGFloat = 33
    static let seen: CGFloat = 50
    /// 이웃한 두 사진의 가운데 사이.
    static let step: CGFloat = photo + 3
    private static let push = (seen - photo) / 2 + 5

    /// 보고 있는 사진에서 [away] 장 떨어진 사진의 가운데.
    static func center(away: CGFloat) -> CGFloat {
        step * away + push * min(max(away, -1), 1)
    }

    /// 띠의 가운데에서 [x] 만큼 떨어진 곳에 가장 가까운 장.
    static func page(at x: CGFloat, place: CGFloat, count: Int) -> Int {
        let guess = Int((place + x / step).rounded())
        let near = max(guess - 2, 0)...max(min(guess + 2, count - 1), max(guess - 2, 0))
        let page = near.min { abs(center(away: CGFloat($0) - place) - x) < abs(center(away: CGFloat($1) - place) - x) }
        return min(page ?? guess, count - 1)
    }
}

/// [seen] 은 보고 있는 사진이면 1, 한 장 넘게 떨어졌으면 0 이다.
private struct StripPhoto: View {
    let page: ViewerPage<Photo>
    let seen: CGFloat
    let library: any PhotoLibrary
    @State private var thumbnail: UIImage?
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let width = FilmstripPlace.photo + (FilmstripPlace.seen - FilmstripPlace.photo) * seen
        let radius = 10 + 6 * seen
        Color(.surfaceContainer)
            .overlay { if let thumbnail { Image(uiImage: thumbnail).resizable().scaledToFill() } }
            .frame(width: width, height: Filmstrip.photoHeight)
            .clipShape(.rect(cornerRadius: radius))
            .background { RoundedRectangle(cornerRadius: radius + 2).fill(.white).opacity(seen).padding(-2) }
            .task(id: page) {
                guard page.photo != nil else {
                    thumbnail = nil
                    return
                }
                for await image in library.thumbnails(of: page.id, side: Int(FilmstripPlace.seen * displayScale)) { thumbnail = image }
            }
    }
}
