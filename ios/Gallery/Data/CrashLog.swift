import MetricKit

/// 앱이 갑자기 꺼진 까닭의 기록. 켠 때만 MetricKit 에서 받고 끄면 지운다.
/// iOS 는 앱이 꺼진 뒤 다시 켤 때 준다. 시뮬레이터에서는 오지 않는다.
@Observable final class CrashLog: NSObject, MXMetricManagerSubscriber {
    /// 남은 기록. 없으면 nil 이다.
    private(set) var text: String?
    private let settings: Settings
    private let file: URL

    private static let separator = "\n---\n"
    /// 켤 때마다 꺼지면 끝없이 는다.
    private static let mostCharacters = 100_000

    var isOn: Bool { settings.values.keepsCrashLog }

    init(settings: Settings) {
        self.settings = settings
        file = settings.folder.appending(path: "crash.log")
        super.init()
        if isOn {
            text = FileManager.default.contents(atPath: file.path).map { String(decoding: $0, as: UTF8.self) }
            MXMetricManager.shared.add(self)
        } else {
            // 끄고 지우는 사이에 앱이 꺼졌으면 남아 있다.
            try? FileManager.default.removeItem(at: file)
        }
    }

    func turnOn() {
        settings.values.keepsCrashLog = true
        MXMetricManager.shared.add(self)
    }

    func turnOff() {
        settings.values.keepsCrashLog = false
        MXMetricManager.shared.remove(self)
        try? FileManager.default.removeItem(at: file)
        text = nil
    }

    /// 화면 밖의 줄에서 온다.
    nonisolated func didReceive(_ payloads: [MXDiagnosticPayload]) {
        let reports = payloads.flatMap { CrashReport.reports(in: $0.dictionaryRepresentation()) }
        Task { @MainActor in add(reports) }
    }

    /// 넘치면 최근 것부터 남긴다. 하나만으로 넘치면 그 끝을 남긴다.
    func add(_ reports: [String]) {
        // 끈 뒤에 늦게 온 것은 버린다.
        guard isOn, !reports.isEmpty else { return }
        var log = ([text].compactMap(\.self) + reports).joined(separator: Self.separator)
        let latest = log.suffix(Self.mostCharacters)
        if latest.count < log.count { log = String(latest[(latest.range(of: Self.separator)?.upperBound ?? latest.startIndex)...]) }
        text = log
        try? Data(log.utf8).write(to: file, options: .atomic)
    }
}
