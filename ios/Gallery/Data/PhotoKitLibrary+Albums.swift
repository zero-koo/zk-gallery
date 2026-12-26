import Photos
import Synchronization

/// 사진 앱의 앨범. 지울 때만 iOS 가 확인을 묻는다.
extension PhotoKitLibrary {
    @concurrent func albums(covers: [Album.ID: Photo.ID]) async -> [Album] {
        let mine = PHAssetCollection.mine.map { Album($0, kind: .mine, cover: covers[$0.localIdentifier]) }
        let device = PHAssetCollection.gatheredByDevice.map { Album($0, kind: .device, cover: nil) }
        return mine + device.filter { $0.count > 0 }.sorted { $0.count > $1.count }
    }

    @concurrent func contents(of album: Album.ID, cover: Photo.ID?) async -> AlbumContents? {
        guard let collection = PHAssetCollection.find(album) else { return nil }
        let kind: Album.Kind = collection.assetCollectionSubtype == .albumRegular ? .mine : .device
        var photos: [Photo] = []
        PHAsset.fetchAssets(in: collection, options: .latestInAlbum).enumerateObjects { asset, _, _ in photos.append(Photo(asset)) }
        return AlbumContents(album: Album(collection, kind: kind, cover: cover), photos: photos)
    }

    @concurrent func createAlbum(named name: String) async -> Album.ID? {
        let made = Mutex<Album.ID?>(nil)
        let isDone = await change {
            let request = PHAssetCollectionChangeRequest.creationRequestForAssetCollection(withTitle: name)
            made.withLock { $0 = request.placeholderForCreatedAssetCollection.localIdentifier }
        }
        return isDone ? made.withLock(\.self) : nil
    }

    @concurrent func rename(_ album: Album.ID, to name: String) async -> Bool {
        guard let collection = PHAssetCollection.find(album), collection.canPerform(.rename) else { return false }
        return await change { PHAssetCollectionChangeRequest(for: collection)?.title = name }
    }

    @concurrent func deleteAlbum(_ album: Album.ID) async -> DeleteResult {
        guard let collection = PHAssetCollection.find(album), collection.canPerform(.delete) else { return .failed }
        return await delete { PHAssetCollectionChangeRequest.deleteAssetCollections([collection] as NSArray) }
    }

    @concurrent func add(_ photos: [Photo.ID], to album: Album.ID) async -> Int? {
        guard let collection = PHAssetCollection.find(album), collection.canPerform(.addContent) else { return nil }
        let held = Set(PHAsset.find(photos, in: collection).map(\.localIdentifier))
        // 공유 앨범의 사진은 라이브러리의 것이 아니다.
        let new = PHAsset.find(photos).filter { !held.contains($0.localIdentifier) && $0.sourceType != .typeCloudShared }
        guard !new.isEmpty else { return held.isEmpty ? nil : 0 }
        let isDone = await change { PHAssetCollectionChangeRequest(for: collection)?.addAssets(new as NSArray) }
        return isDone ? new.count : nil
    }

    @concurrent func remove(_ photos: [Photo.ID], from album: Album.ID) async -> Bool {
        guard let collection = PHAssetCollection.find(album), collection.canPerform(.removeContent) else { return false }
        let assets = PHAsset.find(photos, in: collection)
        return await change { PHAssetCollectionChangeRequest(for: collection)?.removeAssets(assets as NSArray) }
    }
}

extension Album {
    fileprivate nonisolated init(_ collection: PHAssetCollection, kind: Kind, cover: Photo.ID?) {
        let photos = PHAsset.fetchAssets(in: collection, options: .latestInAlbum)
        let chosen = cover.flatMap { PHAsset.find([$0], in: collection).first }
        let latest = photos.objects(at: IndexSet(integersIn: 0..<min(photos.count, Self.stripCount)))
        let strip = [chosen].compactMap(\.self) + latest.filter { $0.localIdentifier != chosen?.localIdentifier }
        self.init(
            id: collection.localIdentifier,
            kind: kind,
            name: collection.localizedTitle,
            count: photos.count,
            strip: strip.prefix(Self.stripCount).map(Photo.init),
            hasChosenCover: chosen != nil,
            abilities: AlbumAbilities(
                canRename: collection.canPerform(.rename),
                canDelete: collection.canPerform(.delete),
                canAdd: collection.canPerform(.addContent),
                canRemove: collection.canPerform(.removeContent)
            )
        )
    }
}

extension PHAssetCollection {
    fileprivate nonisolated static func find(_ album: Album.ID) -> PHAssetCollection? {
        fetchAssetCollections(withLocalIdentifiers: [album], options: nil).firstObject
    }

    /// 사용자가 만든 앨범. 사진 앱에 놓인 순서대로 놓고 폴더 안의 것도 꺼낸다.
    fileprivate nonisolated static var mine: [PHAssetCollection] {
        func albums(in collections: PHFetchResult<PHCollection>) -> [PHAssetCollection] {
            collections.objects(at: IndexSet(integersIn: 0..<collections.count)).flatMap { collection -> [PHAssetCollection] in
                if let folder = collection as? PHCollectionList { return albums(in: fetchCollections(in: folder, options: nil)) }
                return [collection as? PHAssetCollection].compactMap(\.self).filter { $0.assetCollectionSubtype == .albumRegular }
            }
        }
        let inOrder = albums(in: fetchTopLevelUserCollections(with: nil))
        // 일부 허용에서는 위의 질의가 비어 있다. 이 앱이 만든 앨범은 종류로 찾아야 나온다.
        let all = fetchAssetCollections(with: .album, subtype: .albumRegular, options: nil)
        let known = Set(inOrder.map(\.localIdentifier))
        return inOrder + all.objects(at: IndexSet(integersIn: 0..<all.count)).filter { !known.contains($0.localIdentifier) }
    }

    /// 사진 앱이 스스로 모으거나 다른 곳에서 온 앨범.
    fileprivate nonisolated static var gatheredByDevice: [PHAssetCollection] {
        let kinds: [(PHAssetCollectionType, [PHAssetCollectionSubtype])] = [
            (
                .smartAlbum,
                [
                    .smartAlbumSelfPortraits, .smartAlbumScreenshots, .smartAlbumPanoramas, .smartAlbumDepthEffect, .smartAlbumLivePhotos,
                    .smartAlbumAnimated, .smartAlbumBursts, .smartAlbumRAW, .smartAlbumLongExposures, .smartAlbumSpatial,
                ]
            ),
            (.album, [.albumCloudShared, .albumImported, .albumSyncedAlbum, .albumSyncedEvent, .albumSyncedFaces]),
        ]
        return kinds.flatMap { type, subtypes in
            subtypes.flatMap { subtype in
                let found = fetchAssetCollections(with: type, subtype: subtype, options: nil)
                return found.objects(at: IndexSet(integersIn: 0..<found.count))
            }
        }
    }
}

extension PHAsset {
    /// 그 앨범에 든 것만 찾는다.
    fileprivate nonisolated static func find(_ photos: [Photo.ID], in album: PHAssetCollection) -> [PHAsset] {
        let options = PHFetchOptions.latestInAlbum
        options.predicate = NSPredicate(format: "localIdentifier IN %@", photos)
        let found = fetchAssets(in: album, options: options)
        return found.objects(at: IndexSet(integersIn: 0..<found.count))
    }
}

extension PHFetchOptions {
    fileprivate nonisolated static var latestInAlbum: PHFetchOptions {
        let options = PHFetchOptions.everySource
        options.includeAssetSourceTypes.insert(.typeCloudShared)
        options.predicate = NSPredicate(format: "mediaType == %d", PHAssetMediaType.image.rawValue)
        options.sortDescriptors = [NSSortDescriptor(key: "creationDate", ascending: false)]
        return options
    }
}
