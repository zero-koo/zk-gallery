#if DEBUG || MEASURES
    import Photos
    import SwiftUI

    /// `ios/measure.sh` 가 릴리스에 `MEASURES` 를 더해 만들고 켠다. 디버그에도 있는 것은 앱을 고칠 때 함께 컴파일해 보려는 것이다.
    /// 화면을 코드로 넘기고, 잰 값을 한 줄로 적고 앱을 끝낸다.
    @MainActor enum Measure {
        struct Screens {
            let show: (MenuTab) -> Void
            let openFirstPhoto: () -> Void
        }

        private enum Scenario {
            case start, viewer
            case grid(speed: Double)
            case calendar(speed: Double)

            /// 넘기지 않는 빠르기는 멀쩡해 보이는 값을 남기므로 받지 않는다.
            init(_ name: String, speed: Double) {
                switch name {
                case "start": self = .start
                case "viewer": self = .viewer
                case "grid" where speed > 0: self = .grid(speed: speed)
                case "calendar" where speed > 0: self = .calendar(speed: speed)
                default: Measure.finish("wrong \(name) speed=\(speed)")
                }
            }
        }

        static func run(_ screens: Screens) async {
            let arguments = UserDefaults.standard
            if arguments.integer(forKey: "seed") > 0 {
                seed(arguments.integer(forKey: "seed"), after: arguments.integer(forKey: "seeded"))
                finish("seeded")
            }
            guard let name = arguments.string(forKey: "measure") else { return }
            let speed = arguments.double(forKey: "speed")
            let scenario = Scenario(name, speed: speed)
            let grid = await scroll { $0.contentSize.height > $0.bounds.height * 4 }
            await nextFrame()
            let start = Date.now.timeIntervalSince(processStart) * 1000
            if case .start = scenario { finish("start ms=\(Int(start)) memory=\(memory())") }

            // 켠 뒤의 일이 끝나기를 기다린다.
            try? await Task.sleep(for: .seconds(3))
            let frames = Frames()
            switch scenario {
            case .start: break
            case .grid(let speed): await move(grid, speed: speed, for: 10)
            case .calendar(let speed):
                screens.show(.calendar)
                let calendar = await scroll { $0 !== grid && $0.contentSize.height > $0.bounds.height * 4 }
                try? await Task.sleep(for: .seconds(2))
                frames.clear()
                await move(calendar, speed: -speed, for: 10)
            case .viewer:
                screens.openFirstPhoto()
                let pager = await scroll { $0.isPagingEnabled && $0.contentSize.width > $0.bounds.width * 4 }
                try? await Task.sleep(for: .seconds(2))
                frames.clear()
                for _ in 0..<25 {
                    pager.setContentOffset(CGPoint(x: pager.contentOffset.x + pager.bounds.width, y: 0), animated: true)
                    try? await Task.sleep(for: .milliseconds(400))
                }
            }
            finish("\(name) speed=\(Int(speed)) \(frames.summary)")
        }

        private static func finish(_ line: String) -> Never {
            print("MEASURED \(line)")
            fflush(stdout)
            exit(0)
        }

        // MARK: 화면

        /// 손가락 대신 자리를 옮긴다. [speed] 가 음수면 보던 곳에서 위로 간다.
        private static func move(_ scroll: UIScrollView, speed: Double, for seconds: Double) async {
            let start = CACurrentMediaTime()
            var now = start
            let first = speed < 0 ? scroll.contentOffset.y : 0
            let end = max(scroll.contentSize.height - scroll.bounds.height, first)
            while now - start < seconds {
                now = await nextFrame()
                scroll.contentOffset.y = min(max(first + (now - start) * speed, 0), end)
            }
        }

        private static func scroll(where isWanted: (UIScrollView) -> Bool) async -> UIScrollView {
            while true {
                for scene in UIApplication.shared.connectedScenes {
                    for window in (scene as? UIWindowScene)?.windows ?? [] {
                        if let found = scrolls(in: window).first(where: { $0.window != nil && isWanted($0) }) { return found }
                    }
                }
                await nextFrame()
            }
        }

        private static func scrolls(in view: UIView) -> [UIScrollView] {
            ((view as? UIScrollView).map { [$0] } ?? []) + view.subviews.flatMap(scrolls)
        }

        @discardableResult private static func nextFrame() async -> CFTimeInterval {
            await withCheckedContinuation { next in Tick { next.resume(returning: $0) } }
        }

        // MARK: 프로세스

        private static var processStart: Date {
            var info = kinfo_proc()
            var size = MemoryLayout<kinfo_proc>.stride
            var name = [CTL_KERN, KERN_PROC, KERN_PROC_PID, getpid()]
            sysctl(&name, 4, &info, &size, nil, 0)
            let start = info.kp_proc.p_starttime
            return Date(timeIntervalSince1970: Double(start.tv_sec) + Double(start.tv_usec) / 1_000_000)
        }

        /// Xcode 와 `footprint` 가 보이는 것과 같은 값. MB 다.
        fileprivate static func memory() -> Int {
            var info = task_vm_info_data_t()
            var count = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
            withUnsafeMutablePointer(to: &info) { info in
                info.withMemoryRebound(to: integer_t.self, capacity: Int(count)) {
                    _ = task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &count)
                }
            }
            return Int(info.phys_footprint / 1_048_576)
        }

        // MARK: 시험 사진

        /// 하루에 열 장씩 어제부터 거꾸로 넣는다. [seeded] 는 앞서 넣은 장수다.
        private static func seed(_ count: Int, after seeded: Int) {
            let pictures = (0..<40).map { picture($0) }
            let noon = Calendar.current.startOfDay(for: .now).addingTimeInterval(-12 * 3600)
            for first in stride(from: seeded, to: seeded + count, by: 200) {
                add(first..<min(first + 200, seeded + count), pictures: pictures, before: noon)
            }
        }

        private nonisolated static func add(_ photos: Range<Int>, pictures: [Data], before noon: Date) {
            do {
                try PHPhotoLibrary.shared().performChangesAndWait {
                    for index in photos {
                        let request = PHAssetCreationRequest.forAsset()
                        request.addResource(with: .photo, data: pictures[index % pictures.count], options: nil)
                        request.creationDate = noon.addingTimeInterval(-Double(index / 10) * 86400 - Double(index % 10) * 60)
                    }
                }
            } catch { fatalError("\(error)") }
        }

        private static func picture(_ index: Int) -> Data {
            let size = CGSize(width: 1600, height: 1200)
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            return UIGraphicsImageRenderer(size: size, format: format).jpegData(withCompressionQuality: 0.8) { context in
                for row in 0..<24 {
                    for column in 0..<32 {
                        UIColor(
                            hue: CGFloat((index * 37 + row * column) % 100) / 100, saturation: 0.5, brightness: 0.5 + CGFloat(column) / 64,
                            alpha: 1
                        ).setFill()
                        context.fill(CGRect(x: column * 50, y: row * 50, width: 50, height: 50))
                    }
                }
            }
        }
    }

    /// 화면이 바뀐 사이의 시간과, 그동안 화면 스레드가 쓴 CPU 시간.
    /// 긴 프레임에서 CPU 시간도 길면 앱이 한 일이고, 짧으면 기다렸거나 맥이 다른 일로 바빴던 것이다.
    @MainActor private final class Frames: NSObject {
        private var all: [(time: Double, cpu: Double)] = []
        private var last: (time: Double, cpu: Double)?
        private var peak = 0
        private var link: CADisplayLink?

        override init() {
            super.init()
            link = CADisplayLink(target: self, selector: #selector(tick))
            link?.add(to: .main, forMode: .common)
        }

        func clear() {
            all = []
            last = nil
            peak = 0
        }

        @objc private func tick(_ link: CADisplayLink) {
            let now = (time: link.timestamp * 1000, cpu: Double(clock_gettime_nsec_np(CLOCK_THREAD_CPUTIME_ID)) / 1_000_000)
            if let last { all.append((now.time - last.time, now.cpu - last.cpu)) }
            last = now
            peak = max(peak, Measure.memory())
        }

        var summary: String {
            let times = all.map(\.time).sorted()
            func at(_ part: Double) -> String { ms(times[min(Int(Double(times.count) * part), times.count - 1)]) }
            // 60Hz 에서 한 번 거른 33.3ms 가 반올림에 따라 들고 나지 않게 조금 위에서 가른다.
            let long = all.enumerated().filter { $0.element.time > 34 }.map { "\($0.offset):\(ms($0.element.time))/\(ms($0.element.cpu))" }
            return "frames=\(times.count) p50=\(at(0.5)) p95=\(at(0.95)) p99=\(at(0.99)) max=\(at(1)) over33=\(long.count) "
                + "memory=\(peak) long=[\(long.joined(separator: " "))]"
        }

        private func ms(_ value: Double) -> String { String(format: "%.1f", value) }
    }

    /// 다음 프레임에 한 번 부른다.
    @MainActor private final class Tick: NSObject {
        private let then: (CFTimeInterval) -> Void

        @discardableResult init(then: @escaping (CFTimeInterval) -> Void) {
            self.then = then
            super.init()
            CADisplayLink(target: self, selector: #selector(tick)).add(to: .main, forMode: .common)
        }

        @objc private func tick(_ link: CADisplayLink) {
            link.invalidate()
            then(link.targetTimestamp)
        }
    }
#endif
