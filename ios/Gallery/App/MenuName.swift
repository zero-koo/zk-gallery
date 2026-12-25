import UIKit

enum MenuName {
    /// 가장 긴 이름도 너비에 들어가는 글자의 크기. 모든 자리가 같은 크기를 쓴다. 9pt 보다 작아야 들어가면 nil 이고, 이름은 낭독기에만 알린다.
    static func size(for names: [String], in width: CGFloat, largest: CGFloat) -> CGFloat? {
        stride(from: largest, through: 9, by: -0.5).first { size in
            let font = UIFont.systemFont(ofSize: size, weight: .bold)
            return names.allSatisfy { ($0 as NSString).size(withAttributes: [.font: font]).width <= width }
        }
    }
}
