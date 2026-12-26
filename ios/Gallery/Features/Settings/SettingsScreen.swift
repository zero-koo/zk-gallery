import SwiftUI

struct SettingsScreen: View {
    @Environment(Settings.self) private var settings
    @Environment(CrashLog.self) private var crashLog
    @State private var isWide = false

    var body: some View {
        @Bindable var settings = settings
        GroupList(title: .settings) {
            Section {
                ChoiceChips(choices: Theme.allCases, chosen: $settings.values.theme) { Text($0.name) }
            } header: {
                GroupTitle(.theme)
            }
            Section {
                VStack(alignment: .leading, spacing: 4) {
                    ChoiceChips(
                        choices: Columns.choices(isWide: isWide),
                        chosen: isWide ? $settings.values.wideColumns : $settings.values.narrowColumns
                    ) { Text(.columns($0)) }
                    Text(isWide ? .gridColumnsWide : .gridColumnsNarrow)
                        .textRole(.bodyMedium)
                        .foregroundStyle(.onSurfaceVariant)
                }
            } header: {
                GroupTitle(.gridColumns)
            }
            Section {
                GroupRow(.hiddenPhotos, .hiddenPhotosDetail)
            } header: {
                GroupTitle(.photos)
            }
            Section {
                PlacesToggle(isOn: $settings.values.readsPlaces)
            } header: {
                GroupTitle(.map)
            }
            Section {
                CrashLogToggle(crashLog: crashLog)
                if crashLog.isOn {
                    NavigationLink(value: Page.crashLog) { GroupRow(.showCrashLog, .showCrashLogDetail) }
                }
            } header: {
                GroupTitle(.crashLog)
            }
        }
        .onGeometryChange(for: Bool.self) {
            $0.size.width >= Columns.wideWindow
        } action: {
            isWide = $0
        }
    }
}

extension Theme {
    fileprivate var name: LocalizedStringResource {
        switch self {
        case .device: .themeDevice
        case .light: .themeLight
        case .dark: .themeDark
        }
    }
}

/// 켤 때는 지도에서처럼 까닭을 먼저 보인다. 끄는 것은 묻지 않는다.
private struct PlacesToggle: View {
    @Binding var isOn: Bool
    @State private var isAsking = false

    var body: some View {
        Toggle(isOn: Binding(get: { isOn }, set: { if $0 { isAsking = true } else { isOn = false } })) {
            GroupRow(.readPlaces, .readPlacesDetail)
        }
        .tint(.accentColor)
        .alert(Text(.readPlaces), isPresented: $isAsking) {
            Button(.placeStart) { isOn = true }
            Button(.cancel, role: .cancel) {}
        } message: {
            Text(.placePromise)
        }
    }
}

/// 지울 기록이 있으면 끄기 전에 묻는다.
private struct CrashLogToggle: View {
    let crashLog: CrashLog
    @State private var isAsking = false

    var body: some View {
        Toggle(isOn: Binding(get: { crashLog.isOn }, set: { turn(on: $0) })) {
            GroupRow(.keepCrashLog, .keepCrashLogDetail)
        }
        .tint(.accentColor)
        .alert(Text(.stopCrashLogQuestion), isPresented: $isAsking) {
            Button(.turnOff, role: .destructive, action: crashLog.turnOff)
            Button(.cancel, role: .cancel) {}
        } message: {
            Text(.stopCrashLogDetail)
        }
    }

    private func turn(on: Bool) {
        if on {
            crashLog.turnOn()
        } else if crashLog.text == nil {
            crashLog.turnOff()
        } else {
            isAsking = true
        }
    }
}
