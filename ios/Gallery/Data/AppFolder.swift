import Foundation

/// 앱이 저장하는 것을 모두 담는 폴더. 백업에서 뺀다.
nonisolated enum AppFolder {
    static let url = URL.applicationSupportDirectory.appending(path: "gallery", directoryHint: .isDirectory)

    static func read<Value: Decodable>(_: Value.Type, from file: String, in folder: URL) -> Value? {
        FileManager.default.contents(atPath: folder.appending(path: file).path).flatMap { try? JSONDecoder().decode(Value.self, from: $0) }
    }

    /// 담지 못해도 켜 있는 동안은 고른 값으로 쓴다.
    static func write(_ value: some Encodable, to file: String, in folder: URL) {
        var folder = folder
        var withoutBackup = URLResourceValues()
        withoutBackup.isExcludedFromBackup = true
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? folder.setResourceValues(withoutBackup)
        try? JSONEncoder().encode(value).write(to: folder.appending(path: file), options: .atomic)
    }
}
