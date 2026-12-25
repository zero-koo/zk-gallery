import Foundation

/// 벌리거나 오므려 고르는 열 수.
nonisolated enum Columns {
    /// 창의 너비가 이보다 좁으면 좁은 화면이다. 열 수를 따로 기억한다.
    static let wideWindow: CGFloat = 600

    static func choices(isWide: Bool) -> [Int] { isWide ? [2, 3, 4, 6, 8] : [2, 3, 4, 6] }

    /// 이보다 작게 움직인 것은 열 수를 바꾸려는 것이 아니다.
    private static let smallestChange: CGFloat = 0.15

    /// [scale] 배로 벌렸다 놓았을 때의 열 수. 손을 뗀 크기에 가장 가까운 것이고, 바꾸려는 쪽으로 적어도 한 단계는 간다.
    static func after(pinch scale: CGFloat, from columns: Int, choices: [Int]) -> Int {
        guard abs(scale - 1) >= smallestChange else { return columns }
        return choices.filter { scale > 1 ? $0 < columns : $0 > columns }
            .min { distance($0, scale, columns) < distance($1, scale, columns) } ?? columns
    }

    private static func distance(_ choice: Int, _ scale: CGFloat, _ columns: Int) -> CGFloat {
        abs(log(CGFloat(choice) * scale / CGFloat(columns)))
    }
}
