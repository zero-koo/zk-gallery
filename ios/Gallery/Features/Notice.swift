import SwiftUI

/// 잠깐 떴다 사라지는 알림. 같은 글이라도 다시 알리면 다른 것이다.
struct Notice: Equatable {
    private let id = UUID()
    let text: LocalizedStringResource

    init(_ text: LocalizedStringResource) {
        self.text = text
    }

    static func == (one: Self, other: Self) -> Bool { one.id == other.id }
}

struct NoticeBubble: View {
    let notice: Notice
    let onHide: () -> Void
    @Environment(\.hidesByItself) private var hidesByItself

    var body: some View {
        Text(notice.text)
            .textRole(.titleMedium)
            .modifier(GlassBubble())
            .task(id: notice) {
                AccessibilityNotification.Announcement(String(localized: notice.text)).post()
                guard hidesByItself else { return }
                try? await Task.sleep(for: .seconds(3))
                if !Task.isCancelled { onHide() }
            }
    }
}

/// iCloud 에서 받은 만큼. [onCancel] 이 있으면 그만두는 단추를 둔다.
struct ReceivingBubble: View {
    let name: LocalizedStringResource
    /// 0 부터 1 까지.
    let part: Double
    var onCancel: (() -> Void)?

    var body: some View {
        HStack(spacing: 14) {
            HStack(spacing: 10) {
                // 시스템의 둥근 진행 표시는 받은 만큼을 보이지 않는다.
                Circle()
                    .stroke(.onSurface.opacity(0.25), lineWidth: 3)
                    .overlay {
                        Circle().trim(from: 0, to: part).stroke(.onSurface, style: .init(lineWidth: 3, lineCap: .round))
                            .rotationEffect(.degrees(-90))
                    }
                    .frame(width: 20, height: 20)
                Text(name)
                    .textRole(.titleMedium)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(name))
            .accessibilityValue(Text(part, format: .percent.precision(.fractionLength(0))))
            if let onCancel {
                Button(action: onCancel) {
                    Text(.cancel)
                        .textRole(.titleMedium)
                        .foregroundStyle(.accent)
                        .frame(minHeight: 48)
                        .contentShape(.rect)
                }
                .buttonStyle(.plain)
            }
        }
        .modifier(GlassBubble())
    }
}

struct GlassBubble: ViewModifier {
    func body(content: Content) -> some View {
        content
            .multilineTextAlignment(.center)
            .foregroundStyle(.onSurface)
            .padding(.horizontal, 20)
            .padding(.vertical, 6)
            .frame(minHeight: 48)
            .glassEffect(.regular, in: .rect(cornerRadius: 24))
    }
}
