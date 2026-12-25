import Foundation
import Testing

@testable import Gallery

struct SettingsTests {
    @Test func keepsTheColumnsOutOfBackups() throws {
        let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
        defer { try? FileManager.default.removeItem(at: folder) }
        #expect(Settings(folder: folder).values == .init(narrowColumns: 4, wideColumns: 6))

        Settings(folder: folder).values.narrowColumns = 2

        #expect(Settings(folder: folder).values == .init(narrowColumns: 2, wideColumns: 6))
        #expect(try folder.resourceValues(forKeys: [.isExcludedFromBackupKey]).isExcludedFromBackup == true)
    }
}
