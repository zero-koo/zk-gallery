import Foundation
import MetricKit
import Testing

@testable import Gallery

struct CrashLogTests {
    private let folder = URL.temporaryDirectory.appending(path: UUID().uuidString, directoryHint: .isDirectory)
    private var file: URL { folder.appending(path: "crash.log") }

    @Test(.timeLimit(.minutes(1))) func writesOnlyWhereTheAppStopped() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let log = open()
        log.turnOn()

        log.didReceive([FakePayload()])
        while log.text == nil { await Task.yield() }

        let expected = """
            app=0.1.0 (1) model=iPhone18,3 os=iPhone OS 26.5 (23F77)
            exception=6 signal=5
            Gallery 70B89F27-1634-3580-A695-57CDB41D7743 0x100b04f08 +123456
            UIKitCore 5E27C2B9-8F0E-3D6B-9E0D-2B5F7C1A4E88 0x1ab6935b8 +4567
            """
        #expect(log.text == expected)
        #expect(try String(contentsOf: file, encoding: .utf8) == expected)
    }

    @Test(arguments: FakeCrash.secrets) func neverWritesNamesPathsOrPlaces(secret: String) throws {
        let everything =
            "\(FakeCrash.payload)" + (try String(data: JSONSerialization.data(withJSONObject: FakeCrash.payload), encoding: .utf8) ?? "")
        #expect(everything.contains(secret) || everything.contains(secret.replacing("/", with: "\\/")))

        #expect(!CrashReport.reports(in: FakeCrash.payload).joined().contains(secret))
    }

    @Test func keepsTheStackOfEndlessRecursion() {
        var frame: [String: Any] = ["binaryName": "main"]
        for _ in 0..<600 { frame = ["binaryName": "Gallery", "subFrames": [frame]] }
        let stack: [String: Any] = ["threadAttributed": true, "callStackRootFrames": [frame]]

        let report = CrashReport.reports(in: ["crashDiagnostics": [["callStackTree": ["callStacks": [stack]]]]])

        #expect(report.first?.components(separatedBy: "\n").count == 2 + 601)
        #expect(report.first?.hasSuffix("main ? 0x? +?") == true)
    }

    @Test func staysUntilTurnedOff() {
        defer { try? FileManager.default.removeItem(at: folder) }
        let log = open()
        log.add(["before"])
        #expect(log.text == nil)

        log.turnOn()
        log.add(["first"])
        log.add(["second"])
        #expect(open().text == "first\n---\nsecond")

        log.turnOff()
        log.add(["late"])
        #expect(log.text == nil)
        #expect(!FileManager.default.fileExists(atPath: file.path))
        #expect(!open().isOn)
    }

    @Test func dropsTheOldestWhenFull() {
        defer { try? FileManager.default.removeItem(at: folder) }
        let log = open()
        log.turnOn()
        let newer = [String](repeating: String(repeating: "b", count: 40_000), count: 2)

        log.add([String(repeating: "a", count: 40_000)])
        log.add(newer)

        #expect(log.text == newer.joined(separator: "\n---\n"))
    }

    @Test func cutsOneReportThatIsTooLong() {
        defer { try? FileManager.default.removeItem(at: folder) }
        let log = open()
        log.turnOn()

        log.add(["old"])
        log.add([String(repeating: "a", count: 10) + String(repeating: "b", count: 100_000)])

        #expect(log.text == String(repeating: "b", count: 100_000))
    }

    private func open() -> CrashLog { CrashLog(settings: Settings(folder: folder)) }
}

/// MetricKit 이 주는 것. 시뮬레이터에는 오지 않는다.
private nonisolated final class FakePayload: MXDiagnosticPayload {
    override func dictionaryRepresentation() -> [AnyHashable: Any] { FakeCrash.payload }
}
