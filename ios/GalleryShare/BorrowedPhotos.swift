import Synchronization
import UIKit
import UniformTypeIdentifiers

/// 다른 앱에서 연 사진 한 장. 기기의 사진이 아니라 날짜도 별도 없다.
nonisolated struct BorrowedPhoto: ViewedPhoto {
    let id: String
    /// 읽기 전에는 0 이다.
    var size = CGSize.zero
    var modified: Date? { nil }
    var spokenName: LocalizedStringResource { .borrowedPhoto }
}

/// 다른 앱에서 연 사진들과 보고 있는 자리. 파일로 남기지 않고, 그림이 필요할 때마다 그 앱에 다시 청한다.
@Observable final class BorrowedPhotos: PhotoPictures {
    private(set) var pages: ViewerPages<BorrowedPhoto>
    var loading = PhotoLoading.ready
    /// 함께 받았지만 사진이 아니라 열지 않은 것.
    let left: Int
    let isShortOfMemory = true

    @ObservationIgnored weak var pager: PhotoPagerView<BorrowedPhoto>?
    @ObservationIgnored private let files: [String: NSItemProvider]

    init(_ received: [NSItemProvider]) {
        let photos = received.filter { $0.pictureType != nil }
        left = received.count - photos.count
        files = Dictionary(uniqueKeysWithValues: photos.enumerated().map { (String($0), $1) })
        pages = ViewerPages(photos.indices.map { BorrowedPhoto(id: String($0)) }, current: "0")
    }

    func move(to place: CGFloat) {
        let page = min(max(Int(place.rounded()), 0), max(pages.pages.count - 1, 0))
        if page != pages.current { pages.turn(to: page) }
    }

    func image(of photo: String, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
        AsyncStream { continuation in
            guard let file = files[photo] else { return continuation.finish() }
            if wanted.part == nil { continuation.yield(.receiving(0)) }
            let reading = Task {
                let picture = await file.picture(wanted)
                guard !Task.isCancelled else { return }
                if let picture {
                    know(picture.size, of: photo)
                    continuation.yield(.image(picture.image))
                } else {
                    continuation.yield(.broken)
                }
                continuation.finish()
            }
            continuation.onTermination = { _ in reading.cancel() }
        }
    }

    /// 크기를 알아야 화면에 놓는다.
    private func know(_ size: CGSize, of photo: String) {
        var photos = pages.pages.compactMap(\.photo)
        guard let index = photos.firstIndex(where: { $0.id == photo }), photos[index].size != size else { return }
        photos[index].size = size
        pages = pages.updated(to: photos, deleted: [])
    }
}

nonisolated extension NSItemProvider {
    fileprivate var pictureType: String? {
        registeredTypeIdentifiers.first { UTType($0)?.conforms(to: .image) == true }
    }

    /// 시스템이 준 임시 파일은 받는 함수가 끝나면 시스템이 지운다. 그 안에서 다 읽는다.
    fileprivate func picture(_ wanted: LargeImage) async -> (image: UIImage, size: CGSize)? {
        guard let type = pictureType else { return nil }
        let request = Mutex<Progress?>(nil)
        return await withTaskCancellationHandler {
            await withCheckedContinuation { continuation in
                let answer = Mutex<CheckedContinuation<(image: UIImage, size: CGSize)?, Never>?>(continuation)
                let progress = loadFileRepresentation(forTypeIdentifier: type) { file, _ in
                    // 그만두면 시스템이 두 번 부르기도 한다. 먼저 온 것만 받는다.
                    let answer = answer.withLock { $0.take() }
                    guard let answer else { return }
                    let isWanted = request.withLock { $0?.isCancelled != true }
                    answer.resume(returning: isWanted ? file.flatMap { Self.read($0, wanted) } : nil)
                }
                request.withLock { $0 = progress }
                if Task.isCancelled { progress.cancel() }
            }
        } onCancel: {
            request.withLock { $0?.cancel() }
        }
    }

    /// 양옆의 사진까지 함께 풀면 메모리가 모자란다. 한 번에 한 장만 푼다.
    private static let one = Mutex(())

    private static func read(_ file: URL, _ wanted: LargeImage) -> (image: UIImage, size: CGSize)? {
        one.withLock { _ in
            autoreleasepool {
                guard let picture = PictureFile(file), let image = picture.image(part: wanted.part, in: wanted.size) else { return nil }
                return (image, picture.size)
            }
        }
    }
}
