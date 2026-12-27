import Foundation

/// 앱이 저장하는 것을 모두 담는 폴더. 백업에서 뺀다.
nonisolated enum AppFolder {
    static let url = URL.applicationSupportDirectory.appending(path: "gallery", directoryHint: .isDirectory)

    /// 읽지 못한 것도 없는 것으로 본다.
    static func read<Value: Decodable>(_: Value.Type, from file: String, in folder: URL) -> Value? {
        try? load(Value.self, from: file, in: folder)
    }

    /// 파일이 없으면 nil 이다. 있는데 읽지 못하면 던진다.
    static func load<Value: Decodable>(_: Value.Type, from file: String, in folder: URL) throws -> Value? {
        let path = folder.appending(path: file).path
        guard FileManager.default.fileExists(atPath: path) else { return nil }
        guard let data = FileManager.default.contents(atPath: path) else { throw CocoaError(.fileReadUnknown) }
        return try JSONDecoder().decode(Value.self, from: data)
    }

    /// 담지 못해도 켜 있는 동안은 고른 값으로 쓴다.
    static func write(_ value: some Encodable, to file: String, in folder: URL) { try? save(value, to: file, in: folder) }

    static func save(_ value: some Encodable, to file: String, in folder: URL) throws {
        var folder = folder
        var withoutBackup = URLResourceValues()
        withoutBackup.isExcludedFromBackup = true
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? folder.setResourceValues(withoutBackup)
        try JSONEncoder().encode(value).write(to: folder.appending(path: file), options: .atomic)
    }
}
