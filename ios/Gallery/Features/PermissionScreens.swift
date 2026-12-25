import SwiftUI

/// 아직 묻지 않았다. 까닭을 먼저 보이고 단추를 눌렀을 때 묻는다.
struct AskPermissionScreen: View {
    let onAllow: () -> Void

    var body: some View {
        Guide(message: .permissionMessage, detail: .permissionPromise, action: .init(name: .permissionAllow, run: onAllow))
    }
}

/// 거절했다. iOS 는 다시 묻지 않으므로 설정에서 바꾸게 한다.
struct OpenSettingsScreen: View {
    @Environment(\.openURL) private var openURL

    var body: some View {
        Guide(message: .permissionMessage, detail: .permissionSettingsHint, action: .init(name: .openSettings, run: openSettings))
    }

    private func openSettings() {
        if let settings = URL(string: UIApplication.openSettingsURLString) { openURL(settings) }
    }
}

/// 사용자가 바꿀 수 없으니 단추를 두지 않는다.
struct RestrictedScreen: View {
    var body: some View {
        Guide(message: .permissionRestricted, detail: .permissionRestrictedDetail)
    }
}
