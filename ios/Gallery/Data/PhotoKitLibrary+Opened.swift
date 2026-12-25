import Photos
import Synchronization

/// 전체 화면에서 사진 한 장을 두고 묻고 고치는 것.
extension PhotoKitLibrary {
    func image(of photo: Photo.ID, _ wanted: LargeImage) -> AsyncStream<ImageStep> {
        opened.image(of: photo, wanted)
    }

    func original(of photo: Photo.ID) -> AsyncStream<FileStep> {
        opened.original(of: photo)
    }

    @concurrent func details(of photo: Photo.ID) async -> PhotoDetails? {
        guard let asset = PHAsset.find(photo) else { return nil }
        var albums: [String] = []
        PHAssetCollection.fetchAssetCollectionsContaining(asset, with: .album, options: nil).enumerateObjects { album, _, _ in
            if album.assetCollectionSubtype == .albumRegular, let name = album.localizedTitle { albums.append(name) }
        }
        let listed = Photo(asset)
        return PhotoDetails(
            taken: listed.taken,
            name: asset.fileName,
            size: listed.size,
            bytes: await asset.originalResource?.bytesOnDevice(),
            albums: albums
        )
    }

    @concurrent func abilities(for photo: Photo.ID) async -> PhotoAbilities {
        guard let asset = PHAsset.find(photo) else { return PhotoAbilities() }
        return PhotoAbilities(canFavorite: asset.canPerform(.properties), canDelete: asset.canPerform(.delete))
    }

    @concurrent func setFavorite(_ isFavorite: Bool, of photo: Photo.ID) async -> Bool {
        // 고칠 수 없는 것을 고치려 하면 앱이 죽는다.
        guard let asset = PHAsset.find(photo), asset.canPerform(.properties) else { return false }
        do {
            try await PHPhotoLibrary.shared().performChanges { PHAssetChangeRequest(for: asset).isFavorite = isFavorite }
            return true
        } catch {
            return false
        }
    }

    @concurrent func delete(_ photo: Photo.ID) async -> DeleteResult {
        guard let asset = PHAsset.find(photo), asset.canPerform(.delete) else { return .failed }
        do {
            try await PHPhotoLibrary.shared().performChanges { PHAssetChangeRequest.deleteAssets([asset] as NSArray) }
            return .deleted
        } catch let error as PHPhotosError where error.code == .userCancelled {
            return .cancelled
        } catch {
            return .failed
        }
    }
}

extension PHAsset {
    @Sendable nonisolated static func find(_ photo: Photo.ID) -> PHAsset? {
        fetchAssets(withLocalIdentifiers: [photo], options: .everySource).firstObject
    }

    /// 편집해도 바뀌지 않는 이름.
    nonisolated var fileName: String? {
        PHAssetResource.assetResources(for: self).first { $0.type == .photo }?.originalFilename
    }

    /// 사진 앱에서 편집했으면 편집한 것이다.
    nonisolated var originalResource: PHAssetResource? {
        let resources = PHAssetResource.assetResources(for: self)
        return resources.first { $0.type == .fullSizePhoto } ?? resources.first { $0.type == .photo }
    }
}

extension PHAssetResource {
    /// 파일의 크기를 알려 주는 속성이 없어 읽어서 센다. 기기에 없으면 nil 이다.
    fileprivate nonisolated func bytesOnDevice() async -> Int64? {
        await withCheckedContinuation { continuation in
            let bytes = Mutex<Int64>(0)
            PHAssetResourceManager.default().requestData(for: self, options: nil) { data in
                bytes.withLock { $0 += Int64(data.count) }
            } completionHandler: { error in
                continuation.resume(returning: error == nil ? bytes.withLock { $0 } : nil)
            }
        }
    }
}
