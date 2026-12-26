import SwiftUI

/// 하나를 고르는 칩의 줄. 고른 것만 바탕을 채운다.
/// 시스템의 나뉜 단추는 글자를 키워도 커지지 않아 쓰지 않는다. 칩은 글자를 따라 커지고 모자라면 줄을 바꾼다.
struct ChoiceChips<Choice: Hashable>: View {
    let choices: [Choice]
    @Binding var chosen: Choice
    let label: (Choice) -> Text

    var body: some View {
        Wrapping {
            ForEach(choices, id: \.self) { choice in
                let isChosen = choice == chosen
                Button {
                    chosen = choice
                } label: {
                    label(choice)
                        .textRole(.labelLarge)
                        .foregroundStyle(isChosen ? .onSecondaryContainer : .onSurface)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background { if isChosen { Capsule().fill(.secondaryContainer) } }
                        .frame(minWidth: 48, minHeight: 48)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(isChosen ? .isSelected : [])
            }
        }
    }
}

/// 왼쪽부터 놓고 모자라면 다음 줄로 넘긴다.
private struct Wrapping: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let frames = frames(of: subviews, in: proposal.width ?? .infinity)
        return CGSize(width: frames.map(\.maxX).max() ?? 0, height: frames.map(\.maxY).max() ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, frame) in zip(subviews, frames(of: subviews, in: bounds.width)) {
            view.place(at: CGPoint(x: bounds.minX + frame.minX, y: bounds.minY + frame.minY), proposal: .init(frame.size))
        }
    }

    private func frames(of views: Subviews, in width: CGFloat) -> [CGRect] {
        var next = CGPoint.zero
        var lineHeight: CGFloat = 0
        return views.map { view in
            let size = view.sizeThatFits(.init(width: width, height: nil))
            if next.x > 0, next.x + size.width > width {
                next = CGPoint(x: 0, y: next.y + lineHeight)
                lineHeight = 0
            }
            defer {
                next.x += size.width + 4
                lineHeight = max(lineHeight, size.height)
            }
            return CGRect(origin: next, size: size)
        }
    }
}
