import SwiftUI

/// 사진 위에 뜨는 유리 단추와 사진 띠.
struct ViewerBars: View {
    let model: ViewerModel
    let onBack: () -> Void
    let onInfo: () -> Void
    @Environment(\.horizontalSizeClass) private var width

    static let topHeight: CGFloat = 52
    private static let bottomHeight: CGFloat = 64
    private static let gap: CGFloat = 14
    private static let bottomMargin: CGFloat = 4
    /// 알림이 이 위에 뜬다.
    static let bottomRoom = bottomHeight + Filmstrip.height + gap * 2 + bottomMargin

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
                .frame(minHeight: Self.bottomHeight)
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
                RoundGlassButton(name: .info, symbol: "info.circle", size: Self.topHeight, action: onInfo)
            }
        }
        .padding(.horizontal, 16)
    }

    private var bottom: some View {
        HStack(spacing: 16) {
            RoundGlassButton(name: .share, symbol: "square.and.arrow.up", size: Self.bottomHeight, action: model.startShare)
                .disabled(model.isSharing)
            if width == .compact { Spacer(minLength: 0) }
            favorite
            if width == .compact { Spacer(minLength: 0) }
            RoundGlassButton(name: .deletePhoto, symbol: "trash", size: Self.bottomHeight) { Task { await model.delete() } }
                .disabled(!model.abilities.canDelete)
        }
        .padding(.horizontal, 20)
    }

    private var favorite: some View {
        let isFavorite = model.isFavorite
        return Button {
            Task { await model.setFavorite(!isFavorite) }
        } label: {
            let star = Image(systemName: isFavorite ? "star.fill" : "star")
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(isFavorite ? .tertiaryFixedDim : .onSurface)
                .shadow(color: .black.opacity(isFavorite ? 0.3 : 0), radius: 0, y: 1)
            let name = Text(.favorites).foregroundStyle(.onSurface).lineLimit(1)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 7) {
                    star
                    name.textRole(.titleMedium)
                }
                VStack(spacing: 2) {
                    star
                    name.textRole(.labelMedium)
                }
            }
            .padding(.horizontal, 24)
            .frame(minHeight: Self.bottomHeight)
            .contentShape(.capsule)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(), in: .capsule)
        .disabled(!model.abilities.canFavorite)
        .opacity(model.abilities.canFavorite ? 1 : 0.4)
        .accessibilityAddTraits(isFavorite ? [.isToggle, .isSelected] : .isToggle)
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

/// 아이콘 하나인 둥근 유리 단추.
struct RoundGlassButton: View {
    let name: LocalizedStringResource
    let symbol: String
    let size: CGFloat
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 20, weight: .semibold))
                .foregroundStyle(.onSurface)
                .opacity(isEnabled ? 1 : 0.4)
                .frame(width: size, height: size)
                .contentShape(.circle)
        }
        .buttonStyle(.plain)
        .glassEffect(.regular.interactive(isEnabled), in: .circle)
        .accessibilityLabel(Text(name))
        .accessibilityShowsLargeContentViewer { Label(String(localized: name), systemImage: symbol) }
    }
}
