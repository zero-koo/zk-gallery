import Foundation

/// 앱을 다시 켜도 남는 설정. 앱의 폴더 하나에 담고 백업에서 뺀다.
@Observable final class Settings {
    struct Values: Codable, Equatable {
        /// 휴대폰만 한 창의 열 수.
        var narrowColumns = 4
        /// 넓은 창의 열 수.
        var wideColumns = 6
    }

    var values: Values {
        didSet { if values != oldValue { save() } }
    }

    static let appFolder = URL.applicationSupportDirectory.appending(path: "gallery", directoryHint: .isDirectory)
    private let folder: URL
    private var file: URL { folder.appending(path: "settings.json") }

    /// 읽지 못하면 처음 값이다.
    init(folder: URL = appFolder) {
        self.folder = folder
        let saved = FileManager.default.contents(atPath: folder.appending(path: "settings.json").path)
        values = saved.flatMap { try? JSONDecoder().decode(Values.self, from: $0) } ?? Values()
    }

    /// 담지 못해도 켜 있는 동안은 고른 값으로 쓴다.
    private func save() {
        var folder = folder
        var withoutBackup = URLResourceValues()
        withoutBackup.isExcludedFromBackup = true
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? folder.setResourceValues(withoutBackup)
        try? JSONEncoder().encode(values).write(to: file, options: .atomic)
    }
}
