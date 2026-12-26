import Photos
import PhotosUI
import Synchronization

struct PhotoKitLibrary: PhotoLibrary {
    private let thumbnails = PhotoKitThumbnails()
    let opened = OpenedPhotos()

    var access: PhotoAccess {
        PhotoAccess(PHPhotoLibrary.authorizationStatus(for: .readWrite))
    }

    var changes: AsyncStream<Void> {
        AsyncStream(bufferingPolicy: .bufferingNewest(1)) { continuation in
            let observer = ChangeObserver { continuation.yield() }
            PHPhotoLibrary.shared().register(observer)
            continuation.onTermination = { _ in PHPhotoLibrary.shared().unregisterChangeObserver(observer) }
        }
    }

    func requestAccess() async {
        _ = await PHPhotoLibrary.requestAuthorization(for: .readWrite)
    }

    func pickPhotos() {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        guard let screen = scenes.first(where: { $0.activationState == .foregroundActive })?.keyWindow?.rootViewController else { return }
        PHPhotoLibrary.shared().presentLimitedLibraryPicker(from: screen)
    }

    @concurrent func photos() async -> [Photo] {
        let assets = PHAsset.fetchAssets(with: .image, options: .everySource)
        var photos: [Photo] = []
        photos.reserveCapacity(assets.count)
        assets.enumerateObjects { asset, _, _ in photos.append(Photo(asset)) }
        return photos
    }

    @concurrent func places() async -> [Photo.ID: Place] {
        var places: [Photo.ID: Place] = [:]
        PHAsset.fetchAssets(with: .image, options: .everySource).enumerateObjects { asset, _, _ in
            guard let at = asset.location?.coordinate, let place = Place(latitude: at.latitude, longitude: at.longitude) else { return }
            places[asset.localIdentifier] = place
        }
        return places
    }

    func thumbnails(of photo: Photo.ID, side: Int) -> AsyncStream<UIImage> {
        thumbnails.images(of: photo, side: side)
    }
}

extension PhotoAccess {
    init(_ status: PHAuthorizationStatus) {
        switch status {
        case .notDetermined: self = .notAsked
        case .restricted: self = .restricted
        case .authorized: self = .full
        case .limited: self = .partial
        case .denied: self = .denied
        @unknown default: self = .denied
        }
    }
}

extension Photo {
    nonisolated init(_ asset: PHAsset) {
        self.init(
            id: asset.localIdentifier,
            // 고친 때는 별만 눌러도 바뀌어 쓰지 않는다.
            taken: asset.creationDate ?? asset.addedDate,
            modified: asset.modificationDate,
            isFavorite: asset.isFavorite,
            size: CGSize(width: asset.pixelWidth, height: asset.pixelHeight)
        )
    }
}

extension PHFetchOptions {
    /// 컴퓨터에서 옮겨 온 사진은 기본 질의에 빠진다.
    nonisolated static var everySource: PHFetchOptions {
        let options = PHFetchOptions()
        options.includeAssetSourceTypes = [.typeUserLibrary, .typeiTunesSynced]
        return options
    }
}

nonisolated final class PhotoKitThumbnails: Sendable {
    private let manager: PHImageManager
    private let find: @Sendable (Photo.ID) -> PHAsset?
    private let queue = DispatchQueue(label: "thumbnails", qos: .userInitiated)

    init(
        manager: PHImageManager = PHCachingImageManager(),
        find: @escaping @Sendable (Photo.ID) -> PHAsset? = PHAsset.find
    ) {
        self.manager = manager
        self.find = find
    }

    /// 인터넷은 허락하지 않는다. 원본이 iCloud 에만 있으면 기기에 있는 흐린 그림만 온다.
    private static var options: PHImageRequestOptions {
        let options = PHImageRequestOptions()
        options.deliveryMode = .opportunistic
        options.resizeMode = .fast
        return options
    }

    func images(of photo: Photo.ID, side: Int) -> AsyncStream<UIImage> {
        AsyncStream { continuation in
            let isCancelled = Mutex(false)
            continuation.onTermination = { _ in isCancelled.withLock { $0 = true } }
            // 사진을 찾는 것은 끝날 때까지 멈춰 있으므로 화면 스레드에서 하지 않는다. 빨리 지나간 칸은 찾지도 않는다.
            queue.async { [manager, find] in
                guard !isCancelled.withLock({ $0 }),
                    let asset = find(photo)
                else { return continuation.finish() }
                let request = manager.requestImage(
                    for: asset,
                    targetSize: CGSize(width: side, height: side),
                    contentMode: .aspectFill,
                    options: Self.options
                ) { image, info in
                    if let image { continuation.yield(image) }
                    if info?[PHImageResultIsDegradedKey] as? Bool != true { continuation.finish() }
                }
                continuation.onTermination = { [manager] ending in
                    if case .cancelled = ending { manager.cancelImageRequest(request) }
                }
                // 청하는 사이에 칸이 사라졌으면 위의 것은 불리지 않는다.
                if isCancelled.withLock({ $0 }) { manager.cancelImageRequest(request) }
            }
        }
    }
}

private nonisolated final class ChangeObserver: NSObject, PHPhotoLibraryChangeObserver, Sendable {
    private let onChange: @Sendable () -> Void

    init(onChange: @escaping @Sendable () -> Void) {
        self.onChange = onChange
    }

    func photoLibraryDidChange(_: PHChange) {
        onChange()
    }
}
