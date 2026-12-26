/// 격자에 놓은 사진이 어디의 것인지. 격자에서 연 전체 화면은 그 안에서만 넘어간다.
nonisolated enum GridSource: Hashable {
    case all
    case day(Day)
}

/// 전체 화면이 커져 나올 칸. 같은 사진이 여러 자리의 격자에 함께 놓일 수 있다.
nonisolated struct OpenedCell: Hashable {
    let grid: GridSource
    let photo: Photo.ID
}
