import UIKit

@testable import Gallery

/// 답을 테스트가 정한다.
final class SlowLibrary: PhotoLibrary {
    var answer: CheckedContinuation<DeleteResult, Never>?
    private(set) var deletes: [[Photo.ID]] = []
    private(set) var favorites: [[Photo.ID]] = []
    var changesFavorites = false
    /// 고치거나 지울 수 없는 사진.
    var fixed: Set<Photo.ID> = []
    /// 원본을 꺼낸 답. 없는 사진은 반쯤 받다가 멈춘다.
    var originals: [Photo.ID: FileStep] = [:]
    /// 원본을 받으면서 얼마나 받았는지 알리지 않는다.
    var staysSilent = false
    var spots: [Photo.ID: Place] = [:]
    var whileReadingPlaces: () -> Void = {}
    private(set) var isShareStopped = false
    let access = PhotoAccess.full
    let changes = AsyncStream<Void> { $0.finish() }

    func requestAccess() async {}
    func pickPhotos() {}
    func photos() async -> [Photo] { [] }
    func places() async -> [Photo.ID: Place] {
        whileReadingPlaces()
        return spots
    }
    func thumbnails(of _: Photo.ID, side _: Int) -> AsyncStream<UIImage> { AsyncStream { $0.finish() } }
    func image(of _: Photo.ID, _: LargeImage) -> AsyncStream<ImageStep> { AsyncStream { $0.finish() } }
    func original(of photo: Photo.ID) -> AsyncStream<FileStep> {
        AsyncStream { continuation in
            if let step = originals[photo] {
                continuation.yield(step)
                continuation.finish()
            } else {
                if !staysSilent { continuation.yield(.receiving(0.5)) }
                continuation.onTermination = { _ in Task { @MainActor in self.isShareStopped = true } }
            }
        }
    }
    func details(of _: Photo.ID) async -> PhotoDetails? { nil }
    func abilities(for photos: [Photo.ID]) async -> [Photo.ID: PhotoAbilities] {
        Dictionary(
            uniqueKeysWithValues: photos.map {
                ($0, PhotoAbilities(canFavorite: !fixed.contains($0), canDelete: !fixed.contains($0), canTag: !fixed.contains($0)))
            })
    }
    func setFavorite(_: Bool, of photos: [Photo.ID]) async -> Bool {
        favorites.append(photos)
        return changesFavorites
    }
    func delete(_ photos: [Photo.ID]) async -> DeleteResult {
        deletes.append(photos)
        return await withCheckedContinuation { answer = $0 }
    }
}

func until(_ condition: () -> Bool) async {
    while !condition() { await Task.yield() }
}
