import Foundation

/// 목록의 태그. 장수와 표지는 지금 볼 수 있는 사진으로 세고, 아래의 태그를 단 사진까지 한 번씩만 센다.
nonisolated struct Tag: Identifiable, Equatable, Sendable {
    typealias ID = UUID

    let id: ID
    let path: TagPath
    fileprivate(set) var count = 0
    /// 가장 최근에 찍은 사진. 볼 수 있는 사진이 없으면 nil 이다.
    fileprivate(set) var cover: Photo?
}

/// 모든 태그와 그것을 단 사진. 사진에는 바로 단 태그만 적는다. 태그가 있으면 그 위의 태그도 늘 있다.
/// 규칙은 docs/adr/0032, 보이지 않는 사진도 남기는 까닭은 docs/adr/0033 에 있다.
nonisolated struct TagBook: Equatable, Sendable {
    struct Entry: Codable, Equatable, Sendable {
        let id: Tag.ID
        fileprivate(set) var path: TagPath
        fileprivate(set) var photos: Set<Photo.ID>
    }

    /// 열쇠는 `TagPath.key` 다. 같은 태그가 둘이 될 수 없다.
    private var entries: [String: Entry] = [:]

    subscript(id: Tag.ID) -> Entry? { entries.values.first { $0.id == id } }

    /// [TagPath] 의 차례대로.
    var inOrder: [Entry] { entries.values.sorted { $0.path < $1.path } }

    func has(_ path: TagPath) -> Bool { entries[path.key] != nil }

    /// [id] 의 이름을 [new] 로 바꾸면 다른 태그와 합쳐지는지. 자기 아래로 옮기면 아래의 태그도 함께 내려가 합쳐지지 않는다.
    func merges(_ id: Tag.ID, into new: TagPath) -> Bool {
        guard let path = self[id]?.path else { return false }
        return has(new) && new.key != path.key && !new.isUnder(path)
    }

    /// 아래의 태그.
    func lower(than path: TagPath) -> [Entry] { entries.values.filter { $0.path.isUnder(path) } }

    /// 이 태그나 아래의 태그를 단 사진. 지금은 볼 수 없는 사진도 있다.
    func photos(with id: Tag.ID) -> Set<Photo.ID> {
        guard let entry = self[id] else { return [] }
        return lower(than: entry.path).reduce(into: entry.photos) { $0.formUnion($1.photos) }
    }

    /// [photos] 는 최근 것부터다.
    func counted(in photos: [Photo]) -> [Tag] {
        let entries = inOrder
        let places = Dictionary(uniqueKeysWithValues: entries.enumerated().map { ($1.path.key, $0) })
        var tags = entries.map { Tag(id: $0.id, path: $0.path) }
        var countedOn: [Photo.ID: [Int]] = [:]
        for entry in entries where !entry.photos.isEmpty {
            let withUpper = sequence(first: entry.path, next: \.parent).compactMap { places[$0.key] }
            for photo in entry.photos { countedOn[photo, default: []] += withUpper }
        }
        for photo in photos {
            for place in Set(countedOn[photo.id] ?? []) {
                tags[place].count += 1
                if tags[place].cover == nil { tags[place].cover = photo }
            }
        }
        return tags
    }

    // MARK: 고치기

    /// 없던 태그면 만들어 단다.
    mutating func add(_ path: TagPath, to photos: Set<Photo.ID>) -> Tag.ID {
        let entry = entry(at: path)
        set(entry.id, on: photos, isOn: true)
        return entry.id
    }

    mutating func set(_ id: Tag.ID, on photos: Set<Photo.ID>, isOn: Bool) {
        guard let key = self[id]?.path.key else { return }
        if isOn { entries[key]?.photos.formUnion(photos) } else { entries[key]?.photos.subtract(photos) }
    }

    /// 아래의 태그도 따라간다. 이미 있는 태그의 이름이면 둘을 합치고, 그때도 [id] 의 태그가 남아 열어 둔 화면이 그 태그를 잃지 않는다.
    mutating func rename(_ id: Tag.ID, to new: TagPath) {
        guard let entry = self[id] else { return }
        let old = entry.path
        let moving = [entry] + lower(than: old).sorted { $0.path.names.count < $1.path.names.count }
        // 「with」를 「with/old」로 바꾸면 옛 자리와 새 자리가 겹친다. 먼저 자리를 비운다.
        for entry in moving { entries[entry.path.key] = nil }
        for var entry in moving {
            let wanted = makingUpper(entry.path.names.dropFirst(old.names.count).reduce(new, +))
            let taken = entries[wanted.key]
            entry.path = taken?.path ?? wanted
            entry.photos.formUnion(taken?.photos ?? [])
            entries[wanted.key] = entry
        }
    }

    /// 아래의 태그까지 지운다. 사진은 남는다.
    mutating func delete(_ id: Tag.ID) {
        guard let path = self[id]?.path else { return }
        for entry in lower(than: path) { entries[entry.path.key] = nil }
        entries[path.key] = nil
    }

    /// 없으면 만든다.
    private mutating func entry(at path: TagPath) -> Entry {
        let path = makingUpper(path)
        let entry = entries[path.key] ?? Entry(id: UUID(), path: path, photos: [])
        entries[path.key] = entry
        return entry
    }

    /// 없는 위의 태그를 만든다. 있는 위의 태그는 먼저 적은 글을 따른다.
    private mutating func makingUpper(_ path: TagPath) -> TagPath {
        guard let parent = path.parent, let name = path.names.last else { return path }
        return entry(at: parent).path + name
    }
}

/// 파일에는 태그를 차례 없이 늘어놓는다.
nonisolated extension TagBook: Codable {
    init(from decoder: Decoder) throws {
        let saved = try decoder.singleValueContainer().decode([Entry].self)
        // iOS 를 올리면 소문자로 바꾸는 표가 달라져 두 태그가 같아질 수 있다.
        entries = Dictionary(saved.map { ($0.path.key, $0) }) { one, other in
            Entry(id: one.id, path: one.path, photos: one.photos.union(other.photos))
        }
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(Array(entries.values))
    }
}
