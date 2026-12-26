import SwiftUI

/// 사진 대신 화면 가운데에 두는 안내. 할 일이 있으면 단추 하나를 더한다.
struct Guide: View {
    struct Action {
        let name: LocalizedStringResource
        let run: () -> Void
    }

    let message: LocalizedStringResource
    var detail: LocalizedStringResource?
    var action: Action?
    var background = Color(.surface)

    var body: some View {
        ScrollView {
            VStack(spacing: 8) {
                Text(message)
                    .textRole(.bodyLarge)
                    .foregroundStyle(.onSurface)
                if let detail {
                    Text(detail)
                        .textRole(.bodyMedium)
                        .foregroundStyle(.onSurfaceVariant)
                }
                if let action {
                    Button(action: action.run) {
                        Text(action.name)
                            .textRole(.labelLarge)
                            .foregroundStyle(.onPrimary)
                    }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.capsule)
                    .controlSize(.large)
                    .padding(.top, 16)
                }
            }
            .multilineTextAlignment(.center)
            .frame(maxWidth: 400)
            .padding(.horizontal, 16)
            .padding(.vertical, 24)
            .frame(maxWidth: .infinity)
        }
        .defaultScrollAnchor(.center, for: .alignment)
        .scrollBounceBehavior(.basedOnSize)
        .background(background)
    }
}

extension View {
    /// 누르지 않아도 나타나는 안내를 화면 낭독기가 스스로 읽게 한다. 떠 있는 채로 [subject] 가 바뀌면 다시 읽는다.
    func announced(_ text: LocalizedStringResource, for subject: String? = nil) -> some View {
        onChange(of: subject, initial: true) { AccessibilityNotification.Announcement(String(localized: text)).post() }
    }
}
