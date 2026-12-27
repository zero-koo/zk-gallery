import Photos
import Synchronization

/// 전체 화면이나 고르기에서 사진을 두고 묻고 고치는 것.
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

    @concurrent func abilities(for photos: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] {
        var abilities: [Photo.ID: PhotoAbilities] = [:]
        for asset in PHAsset.find(photos) {
            abilities[asset.localIdentifier] = PhotoAbilities(
                canFavorite: asset.canPerform(.properties), canDelete: asset.canPerform(.delete),
                canTag: asset.sourceType != .typeCloudShared
            )
        }
        return abilities
    }

    @concurrent func setFavorite(_ isFavorite: Bool, of photos: [Photo.ID]) async -> Bool {
        // 고칠 수 없는 것을 고치려 하면 앱이 죽는다.
        let assets = PHAsset.find(photos)
        guard !assets.isEmpty, assets.allSatisfy({ $0.canPerform(.properties) }) else { return false }
        return await change { for asset in assets { PHAssetChangeRequest(for: asset).isFavorite = isFavorite } }
    }

    @concurrent func delete(_ photos: [Photo.ID]) async -> DeleteResult {
        let assets = PHAsset.find(photos)
        guard !assets.isEmpty, assets.allSatisfy({ $0.canPerform(.delete) }) else { return .failed }
        return await delete { PHAssetChangeRequest.deleteAssets(assets as NSArray) }
    }

    @concurrent func change(_ change: @escaping @Sendable () -> Void) async -> Bool {
        do {
            try await PHPhotoLibrary.shared().performChanges(change)
            return true
        } catch {
            return false
        }
    }

    /// iOS 가 먼저 확인을 묻는 변경.
    @concurrent func delete(_ change: @escaping @Sendable () -> Void) async -> DeleteResult {
        do {
            try await PHPhotoLibrary.shared().performChanges(change)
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
        find([photo]).first
    }

    nonisolated static func find(_ photos: [Photo.ID]) -> [PHAsset] {
        let options = PHFetchOptions.everySource
        // 공유 앨범의 사진은 그 앨범에서만 보이지만 크게 열 수는 있다.
        options.includeAssetSourceTypes.insert(.typeCloudShared)
        let found = fetchAssets(withLocalIdentifiers: photos, options: options)
        return found.objects(at: IndexSet(integersIn: 0..<found.count))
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
