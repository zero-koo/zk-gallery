import Foundation
import Testing

@testable import Gallery

struct SettingsTests {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)

    @Test func keepsWhatWasChosenOutOfBackups() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        #expect(
            Settings(folder: folder).values
                == .init(theme: .device, narrowColumns: 4, wideColumns: 6, readsPlaces: false, keepsCrashLog: false))

        let settings = Settings(folder: folder)
        settings.values.narrowColumns = 2
        settings.values.theme = .dark
        settings.values.readsPlaces = true

        #expect(
            Settings(folder: folder).values
                == .init(theme: .dark, narrowColumns: 2, wideColumns: 6, readsPlaces: true, keepsCrashLog: false))
        #expect(try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true)
    }

    @Test func aFileFromBeforeASettingWasAddedKeepsItsColumns() throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try Data(#"{"narrowColumns":3,"wideColumns":8}"#.utf8).write(to: folder.appending(path: "settings.json"))

        #expect(Settings(folder: folder).values == .init(narrowColumns: 3, wideColumns: 8))
    }
}
