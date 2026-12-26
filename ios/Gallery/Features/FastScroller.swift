import SwiftUI

/// 넘기는 동안 오른쪽에 나오는 유리 손잡이. 끌면 그 비율의 자리로 가고, 도착한 달을 옆에 보여 준다.
struct FastScroller: View {
    /// 넘기는 것 전체의 높이.
    let height: CGFloat
    let scroll: GridScroll
    /// 그 높이에 있는 달. nil 이면 적지 않는다.
    let month: (CGFloat) -> Date?
    let onScroll: (CGFloat) -> Void
    @Environment(\.hidesByItself) private var hidesByItself
    @State private var isShown = false
    /// 끄는 손잡이의 위. 끌지 않으면 nil 이다.
    @State private var dragged: CGFloat?

    /// 이만큼의 화면을 넘을 때만 쓸모 있다.
    private static let fewestScreens: CGFloat = 4

    var body: some View {
        let isMoving = scroll.isMoving || dragged != nil
        ZStack {
            if isShown, height > scroll.place.viewport * Self.fewestScreens {
                FastScrollHandle(height: height, scroll: scroll, month: month, dragged: $dragged, onScroll: onScroll)
                    .transition(.opacity)
            }
        }
        .animation(.default, value: isShown)
        .task(id: isMoving) {
            if !isMoving {
                guard hidesByItself else { return }
                try? await Task.sleep(for: .seconds(1.5))
            }
            if !Task.isCancelled { isShown = isMoving }
        }
        // 화면 낭독기는 격자를 스스로 넘긴다. 나타났다 사라지는 손잡이에는 멈추지 않는다.
        .accessibilityHidden(true)
    }
}

private struct FastScrollHandle: View {
    let height: CGFloat
    let scroll: GridScroll
    let month: (CGFloat) -> Date?
    @Binding var dragged: CGFloat?
    let onScroll: (CGFloat) -> Void

    private static let size = CGSize(width: 38, height: 58)
    /// 손잡이와 화면 끝 사이. 누르는 자리는 화면 끝까지다.
    private static let margin: CGFloat = 6
    private static let touch: CGFloat = 48

    var body: some View {
        let place = scroll.place
        let track = max(place.viewport - Self.size.height, 1)
        let scrollable = max(height - place.viewport, 1)
        let top = dragged ?? min(max(place.offset / scrollable, 0), 1) * track
        HStack(spacing: 10 - (Self.touch - Self.size.width - Self.margin)) {
            if dragged != nil, let month = month(place.offset) {
                Text(month, format: .dateTime.year().month(.wide))
                    .textRole(.titleMedium)
                    .foregroundStyle(.onSurface)
                    .padding(.horizontal, 18)
                    .frame(minHeight: 44)
                    .glassEffect(.regular, in: .capsule)
            }
            Image(systemName: "chevron.up.chevron.down")
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(.onSurface)
                .frame(width: Self.size.width, height: Self.size.height)
                .glassEffect(.regular.interactive(), in: .capsule)
                .padding(.trailing, Self.margin)
                .frame(width: Self.touch, alignment: .trailing)
                .contentShape(.rect)
                .gesture(
                    DragGesture(minimumDistance: 0, coordinateSpace: .global)
                        .updating($isDragging) { _, isDragging, _ in isDragging = true }
                        .onChanged { drag in
                            let start = grabbed ?? top
                            grabbed = start
                            let next = min(max(start + drag.translation.height, 0), track)
                            dragged = next
                            onScroll(next / track * scrollable)
                        }
                )
        }
        .offset(y: top)
        // 시스템이 손짓을 거두어 가면 onEnded 가 오지 않는다.
        .onChange(of: isDragging) {
            if !isDragging {
                grabbed = nil
                dragged = nil
            }
        }
        .onDisappear { dragged = nil }
    }

    /// 끌기 시작할 때 손잡이의 위.
    @State private var grabbed: CGFloat?
    @GestureState private var isDragging = false
}
