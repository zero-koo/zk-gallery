/// 사진 앱의 앨범 하나. 이름과 표지는 기록에 남기지 않는다.
nonisolated struct Album: Identifiable, Equatable, Sendable {
    enum Kind { case mine, device }

    let id: String
    let kind: Kind
    /// 이름이 없을 수 있다.
    let name: String?
    /// 보이는 사진의 장수.
    let count: Int
    /// 표지부터 최근 사진 [stripCount] 장까지.
    let strip: [Photo]
    /// [strip] 의 첫 사진을 사용자가 골랐다.
    let hasChosenCover: Bool
    let abilities: AlbumAbilities

    static let stripCount = 4
}

/// 이 앱이 만들지 않았거나 사진 앱이 스스로 모으는 앨범은 고칠 수 없을 수 있다.
nonisolated struct AlbumAbilities: Equatable, Sendable {
    var canRename = false
    var canDelete = false
    var canAdd = false
    var canRemove = false
}

/// 격자로 연 앨범.
nonisolated struct AlbumContents: Equatable, Sendable {
    let album: Album
    let photos: [Photo]
}
