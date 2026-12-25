import Photos
import PhotosUI

struct PhotoKitLibrary: PhotoLibrary {
    var access: PhotoAccess {
        PhotoAccess(PHPhotoLibrary.authorizationStatus(for: .readWrite)) {
            PHAsset.fetchAssets(with: .image, options: nil).count
        }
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
}

extension PhotoAccess {
    init(_ status: PHAuthorizationStatus, countPicked: () -> Int) {
        switch status {
        case .notDetermined: self = .notAsked
        case .restricted: self = .restricted
        case .authorized: self = .full
        case .limited: self = .partial(picked: countPicked())
        case .denied: self = .denied
        @unknown default: self = .denied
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
