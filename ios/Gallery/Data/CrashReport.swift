import Foundation

/// MetricKit 이 준 것에서 적어도 되는 것만 옮긴 글.
/// 글로 된 까닭(`terminationReason`, `objectiveCexceptionReason`, `virtualMemoryRegionInfo`)에는 이름이나 경로가 들 수 있어 읽지 않는다.
nonisolated enum CrashReport {
    /// [payload] 는 `MXDiagnosticPayload.dictionaryRepresentation()` 이다.
    /// JSON 으로 받으면 무한히 되풀이하다 꺼진 때처럼 스택이 깊을 때 `jsonRepresentation()` 이 nil 이다.
    static func reports(in payload: [AnyHashable: Any]) -> [String] {
        (payload["crashDiagnostics"] as? [[String: Any]] ?? []).map(report)
    }

    private static func report(of crash: [String: Any]) -> String {
        let about = crash["diagnosticMetaData"] as? [String: Any] ?? [:]
        func value(_ key: String) -> String { about[key].map { "\($0)" } ?? "?" }

        let tree = crash["callStackTree"] as? [String: Any]
        let stacks = tree?["callStacks"] as? [[String: Any]] ?? []
        let crashed = stacks.filter { $0["threadAttributed"] as? Bool == true }
        return
            ([
                "app=\(value("appVersion")) (\(value("appBuildVersion"))) model=\(value("deviceType")) os=\(value("osVersion"))",
                "exception=\(value("exceptionType")) signal=\(value("signal"))",
            ] + crashed.flatMap(lines)).joined(separator: "\n")
    }

    private static func lines(of stack: [String: Any]) -> [String] {
        var lines: [String] = []
        var frames = stack["callStackRootFrames"] as? [[String: Any]] ?? []
        while let frame = frames.popLast() {
            let module = frame["binaryName"] as? String ?? "?"
            let build = frame["binaryUUID"].map { "\($0)" } ?? "?"
            let address = (frame["address"] as? UInt64).map { String($0, radix: 16) } ?? "?"
            let offset = (frame["offsetIntoBinaryTextSegment"] as? UInt64).map(String.init) ?? "?"
            lines.append("\(module) \(build) 0x\(address) +\(offset)")
            frames += frame["subFrames"] as? [[String: Any]] ?? []
        }
        return lines
    }
}
