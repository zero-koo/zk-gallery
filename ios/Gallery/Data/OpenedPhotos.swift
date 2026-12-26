import Photos
import Synchronization
import UIKit

/// 크게 열거나 공유하는 사진을 한 장씩 읽는다. iCloud 에서 받아도 된다고 적는 곳은 이 파일뿐이다(docs/adr/0027).
nonisolated final class OpenedPhotos: Sendable {
    private let manager: PHImageManager
    private let find: @Sendable (Photo.ID) -> PHAsset?
    private let queue = DispatchQueue(label: "opened photos", qos: .userInitiated)

    /// 공유하려고 꺼낸 파일이 있는 곳.
    static let shareFolder = URL.temporaryDirectory.appending(path: "share", directoryHint: .isDirectory)

    init(manager: PHImageManager = .default(), find: @escaping @Sendable (Photo.ID) -> PHAsset? = PHAsset.find) {
        self.manager = manager
        self.find = find
    }

    func image(of photo: Photo.ID, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
        AsyncStream { continuation in
            let request = Cancellable()
            continuation.onTermination = { _ in request.cancel() }
            queue.async { [manager, find] in
                guard !request.isCancelled else { return }
                guard let asset = find(photo) else {
                    continuation.yield(.broken)
                    return continuation.finish()
                }
                let isInCloud = Mutex(false)
                let options = PHImageRequestOptions()
                options.isNetworkAccessAllowed = wanted.mayDownload
                options.resizeMode = .exact
                if let part = wanted.part {
                    options.normalizedCropRect = part
                    options.deliveryMode = .highQualityFormat
                }
                options.progressHandler = { progress, _, _, _ in
                    isInCloud.withLock { $0 = true }
                    if progress < 1 { continuation.yield(.receiving(progress)) }
                }
                let id = manager.requestImage(for: asset, targetSize: wanted.size, contentMode: .aspectFit, options: options) {
                    image, info in
                    if let image { continuation.yield(.image(image)) }
                    guard info?[PHImageResultIsDegradedKey] as? Bool != true else { return }
                    if image == nil, info?[PHImageCancelledKey] as? Bool != true {
                        let isAway =
                            isInCloud.withLock { $0 } || info?[PHImageResultIsInCloudKey] as? Bool == true
                            || (info?[PHImageErrorKey] as? any Error).map(Self.needsInternet) == true
                        continuation.yield(isAway ? .notReceived : .broken)
                    }
                    continuation.finish()
                }
                request.onCancel { manager.cancelImageRequest(id) }
            }
        }
    }

    func original(of photo: Photo.ID) -> AsyncStream<FileStep> {
        AsyncStream { continuation in
            let request = Cancellable()
            continuation.onTermination = { _ in request.cancel() }
            queue.async { [find] in
                guard !request.isCancelled else { return }
                let folder = Self.shareFolder.appending(path: UUID().uuidString, directoryHint: .isDirectory)
                guard let asset = find(photo), let resource = asset.originalResource,
                    let file = Self.emptyFile(for: asset, resource, in: folder),
                    let handle = try? FileHandle(forWritingTo: file)
                else {
                    continuation.yield(.failed)
                    return continuation.finish()
                }
                let options = PHAssetResourceRequestOptions()
                options.isNetworkAccessAllowed = true
                options.progressHandler = { progress in if progress < 1 { continuation.yield(.receiving(progress)) } }
                let isWritten = Mutex(true)
                let id = PHAssetResourceManager.default().requestData(for: resource, options: options) { data in
                    do { try handle.write(contentsOf: data) } catch { isWritten.withLock { $0 = false } }
                } completionHandler: { error in
                    try? handle.close()
                    if error == nil, isWritten.withLock({ $0 }), !request.isCancelled {
                        continuation.yield(.file(file))
                    } else {
                        try? FileManager.default.removeItem(at: folder)
                        continuation.yield(.failed)
                    }
                    continuation.finish()
                }
                request.onCancel { PHAssetResourceManager.default().cancelDataRequest(id) }
            }
        }
    }

    /// 편집한 사진의 파일은 이름이 모두 같아 원래 이름을 쓴다.
    private static func emptyFile(for asset: PHAsset, _ resource: PHAssetResource, in folder: URL) -> URL? {
        let name = ((asset.fileName ?? resource.originalFilename) as NSString).deletingPathExtension
        let file = folder.appending(path: name).appendingPathExtension((resource.originalFilename as NSString).pathExtension)
        do {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        } catch {
            return nil
        }
        return FileManager.default.createFile(atPath: file.path, contents: nil) ? file : nil
    }

    private static func needsInternet(_ error: any Error) -> Bool {
        guard let code = (error as? PHPhotosError)?.code else { return false }
        return code == .networkAccessRequired || code == .networkError
    }
}

/// 청하기 전에 그만두어도, 청한 뒤에 그만두어도 한 번 취소한다.
private nonisolated final class Cancellable: Sendable {
    private let state = Mutex<(isCancelled: Bool, action: (@Sendable () -> Void)?)>((false, nil))

    var isCancelled: Bool { state.withLock { $0.isCancelled } }

    func cancel() {
        let action = state.withLock { state in
            state.isCancelled = true
            defer { state.action = nil }
            return state.action
        }
        action?()
    }

    func onCancel(_ action: @escaping @Sendable () -> Void) {
        let isLate = state.withLock { state in
            if !state.isCancelled { state.action = action }
            return state.isCancelled
        }
        if isLate { action() }
    }
}
