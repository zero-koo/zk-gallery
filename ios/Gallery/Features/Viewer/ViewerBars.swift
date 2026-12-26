import SwiftUI

/// 사진 위에 뜨는 유리 단추와 사진 띠.
struct ViewerBars: View {
    let model: ViewerModel
    let onBack: () -> Void
    let onInfo: () -> Void
    let onAddToAlbum: () -> Void
    /// 뺄 수 있는 내 앨범에서 연 것이 아니면 nil 이다.
    let onRemoveFromAlbum: (() -> Void)?

    static let topHeight: CGFloat = 52
    private static let gap: CGFloat = 14
    private static let bottomMargin: CGFloat = 4
    /// 알림이 이 위에 뜬다.
    static let bottomRoom = PhotoActionBar.height + Filmstrip.height + gap * 2 + bottomMargin

    var body: some View {
        VStack(spacing: Self.gap) {
            top
            Spacer()
            if model.pages.pages.count > 1 {
                Filmstrip(model: model)
                    .padding(.horizontal, 12)
            }
            // 없어진 사진에서도 자리를 남긴다. 띠를 끄는 도중에 띠가 움직이지 않는다.
            ZStack { if model.seen != nil { bottom } }
                .frame(minHeight: PhotoActionBar.height)
        }
        .padding(.top, 4)
        .padding(.bottom, Self.bottomMargin)
        .background { shade }
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    /// 흰 사진 위에서도 시각과 배터리가 읽히게 한다.
    private var shade: some View {
        GeometryReader { screen in
            let height = screen.safeAreaInsets.top * 1.75
            LinearGradient(
                stops: [
                    .init(color: .black.opacity(0.55), location: 0), .init(color: .black.opacity(0.55), location: 1 / 1.75),
                    .init(color: .clear, location: 1),
                ],
                startPoint: .top, endPoint: .bottom
            )
            .frame(height: height)
            .offset(y: -screen.safeAreaInsets.top)
        }
        .allowsHitTesting(false)
    }

    private var top: some View {
        HStack(alignment: .top, spacing: 8) {
            RoundGlassButton(name: .back, symbol: "chevron.backward", size: Self.topHeight, action: onBack)
            Spacer(minLength: 0)
            if let photo = model.seen {
                TakenAt(date: photo.taken)
                Spacer(minLength: 0)
                if let onRemoveFromAlbum {
                    Menu {
                        Button(action: onInfo) { Text(.info) }
                        Button(action: onRemoveFromAlbum) { Text(.removeFromAlbum) }
                    } label: {
                        RoundGlassLabel(symbol: "ellipsis", size: Self.topHeight)
                    }
                    .buttonStyle(.plain)
                    .glassEffect(.regular.interactive(), in: .circle)
                    .accessibilityLabel(Text(.more))
                } else {
                    RoundGlassButton(name: .info, symbol: "info.circle", size: Self.topHeight, action: onInfo)
                }
            }
        }
        .containerCornerOffset(.leading, sizeToFit: true)
        .padding(.horizontal, 16)
    }

    private var bottom: some View {
        PhotoActionBar(
            isFavorite: model.isFavorite,
            sharing: model.sharing,
            abilities: model.abilities,
            onShare: model.share,
            onSetFavorite: { isFavorite in Task { await model.setFavorite(isFavorite) } },
            onAddToAlbum: onAddToAlbum,
            onDelete: { Task { await model.delete() } }
        )
    }
}

/// 찍은 날짜와 시각. 올해가 아니면 요일 대신 해를 적는다.
private struct TakenAt: View {
    let date: Date

    var body: some View {
        let isThisYear = Calendar.current.isDate(date, equalTo: .now, toGranularity: .year)
        VStack(spacing: 1) {
            Text(date, format: isThisYear ? .dateTime.month(.wide).day().weekday(.wide) : .dateTime.year().month(.wide).day())
                .textRole(.titleMedium)
            Text(date, format: .dateTime.hour().minute())
                .textRole(.labelMedium)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.5)
        .foregroundStyle(.onSurface)
        .padding(.horizontal, 20)
        .frame(minHeight: ViewerBars.topHeight)
        .glassEffect(.regular, in: .capsule)
        .accessibilityElement(children: .combine)
    }
}
