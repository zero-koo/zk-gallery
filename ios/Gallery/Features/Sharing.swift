import SwiftUI

/// 원본을 하나씩 꺼내 한 번에 보내는 일. iCloud 에만 있으면 받는다. 한 번에 하나만 한다.
@Observable final class Sharing {
    private(set) var stage = Stage.idle

    enum Stage {
        case idle
        /// 금방 끝나면 진행이 깜박이지 않게 처음에는 보이지 않는다.
        case preparing(Progress, isShown: Bool)
        /// 받지 못한 원본이 있어, 나머지라도 보낼지 묻는다.
        case incomplete(SharedFiles, missing: Int)
        /// 공유 판이 떠 있다.
        case ready(SharedFiles)
    }

    struct Progress: Equatable {
        /// 0 부터 1 까지.
        var part: Double
        var isFromCloud: Bool
    }

    @ObservationIgnored private let library: any PhotoLibrary
    @ObservationIgnored private var task: Task<Void, Never>?

    init(library: any PhotoLibrary) {
        self.library = library
    }

    var isIdle: Bool { if case .idle = stage { true } else { false } }
    /// 화면에 보일 진행.
    var progress: Progress? { if case .preparing(let progress, true) = stage { progress } else { nil } }
    var incomplete: (files: SharedFiles, missing: Int)? {
        if case .incomplete(let files, let missing) = stage { (files, missing) } else { nil }
    }
    /// 공유 판을 닫으면 nil 을 넣는다.
    var ready: SharedFiles? {
        get { if case .ready(let files) = stage { files } else { nil } }
        set { if newValue == nil, ready != nil { stop() } }
    }

    /// [onFail] 은 하나도 꺼내지 못했을 때 부른다.
    func start(_ photos: [Photo.ID], onFail: @escaping () -> Void) {
        guard isIdle, !photos.isEmpty else { return }
        stage = .preparing(Progress(part: 0, isFromCloud: false), isShown: false)
        task = Task {
            let files = await originals(of: photos)
            guard !Task.isCancelled else { return files.remove() }
            if files.urls.isEmpty {
                stage = .idle
                onFail()
            } else if files.urls.count < photos.count {
                stage = .incomplete(files, missing: photos.count - files.urls.count)
            } else {
                stage = .ready(files)
            }
        }
    }

    private func originals(of photos: [Photo.ID]) async -> SharedFiles {
        // iCloud 가 첫 값을 늦게 주어도 취소할 수 있어야 한다.
        let slow = Task {
            try? await Task.sleep(for: .milliseconds(500))
            if !Task.isCancelled { show() }
        }
        defer { slow.cancel() }
        var urls: [URL] = []
        for (done, photo) in photos.enumerated() {
            for await step in library.original(of: photo) {
                switch step {
                case .file(let url): urls.append(url)
                case .receiving(let part) where !Task.isCancelled:
                    show(Progress(part: (Double(done) + part) / Double(photos.count), isFromCloud: true))
                case .receiving, .failed: break
                }
            }
            if Task.isCancelled { break }
            if case .preparing(var progress, let isShown) = stage {
                progress.part = Double(done + 1) / Double(photos.count)
                stage = .preparing(progress, isShown: isShown)
            }
        }
        return SharedFiles(urls)
    }

    private func show(_ newer: Progress? = nil) {
        if case .preparing(let progress, _) = stage { stage = .preparing(newer ?? progress, isShown: true) }
    }

    func sendRest() {
        if case .incomplete(let files, _) = stage { stage = .ready(files) }
    }

    /// 어디까지 했든 그만두고 꺼낸 파일을 지운다.
    func stop() {
        task?.cancel()
        task = nil
        switch stage {
        case .incomplete(let files, _), .ready(let files): files.remove()
        case .idle, .preparing: break
        }
        stage = .idle
    }
}
