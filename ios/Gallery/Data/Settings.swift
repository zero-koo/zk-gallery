import Foundation

/// 앱의 밝기.
nonisolated enum Theme: String, Codable, CaseIterable {
    case device, light, dark
}

/// 앱을 다시 켜도 남는 설정. 앱의 폴더 하나에 담고 백업에서 뺀다.
@Observable final class Settings {
    struct Values: Codable, Equatable {
        var theme = Theme.device
        /// 휴대폰만 한 창의 열 수.
        var narrowColumns = 4
        /// 넓은 창의 열 수.
        var wideColumns = 6
        /// 지도에 놓으려고 찍은 곳을 읽는지. 켜기 전에는 읽지도, 지도를 만들지도 않는다.
        var readsPlaces = false
        /// 앱이 갑자기 꺼진 까닭을 남기는지. [CrashLog] 만 바꾼다.
        var keepsCrashLog = false
    }

    var values: Values {
        didSet { if values != oldValue { save() } }
    }

    let folder: URL
    private static let file = "settings.json"

    /// 읽지 못하면 처음 값이다.
    init(folder: URL = AppFolder.url) {
        self.folder = folder
        values = AppFolder.read(Values.self, from: Self.file, in: folder) ?? Values()
    }

    private func save() { AppFolder.write(values, to: Self.file, in: folder) }
}

extension Settings.Values {
    /// 설정이 늘기 전에 담은 파일에는 없는 값이 있다. 없는 것만 처음 값으로 둔다.
    init(from decoder: any Decoder) throws {
        self.init()
        let saved = try decoder.container(keyedBy: CodingKeys.self)
        theme = try saved.decodeIfPresent(Theme.self, forKey: .theme) ?? theme
        narrowColumns = try saved.decodeIfPresent(Int.self, forKey: .narrowColumns) ?? narrowColumns
        wideColumns = try saved.decodeIfPresent(Int.self, forKey: .wideColumns) ?? wideColumns
        readsPlaces = try saved.decodeIfPresent(Bool.self, forKey: .readsPlaces) ?? readsPlaces
        keepsCrashLog = try saved.decodeIfPresent(Bool.self, forKey: .keepsCrashLog) ?? keepsCrashLog
    }
}
