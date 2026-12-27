import SwiftUI

/// 날짜 띠의 날짜 하나. 그날의 사진을 넘기는 동안 제목 아래에 머물다가 그날의 끝과 함께 올라간다.
/// 사진마다 날짜를 읽으므로 화면 낭독기에는 없다.
struct DateLabel: View {
    let date: Date
    let isToday: Bool
    let dayHeight: CGFloat
    let cell: CGFloat
    /// 1 을 넣으면 소수점 아래가 잘린다.
    @ScaledMetric(relativeTo: .caption) private var hundred = 100

    /// 날짜가 제목 뒤로 이만큼 올라가면 다 옅어진다.
    private nonisolated static let fade: CGFloat = 16

    var body: some View {
        let size = DateLabelSize(cell: cell, textScale: hundred / 100, widest: DateLabelSize.widestText)
        let (dayHeight, height) = (dayHeight, size.height)
        VStack(spacing: size.gap) {
            Text(verbatim: "\(Calendar.current.component(.day, from: date))")
                .font(.custom(Font.dateNumberName, fixedSize: size.number))
                .foregroundStyle(isToday ? .accent : .onSurface)
                .frame(height: size.number)
            // 날짜를 받는 Text 는 첫 글자를 크게 써서 달력의 요일과 달라진다.
            Text(verbatim: date.formatted(.dateTime.weekday(.abbreviated)))
                .font(.system(size: size.name, weight: .semibold))
                .foregroundStyle(.onSurfaceVariant)
                .frame(height: size.nameHeight)
        }
        .fixedSize()
        .padding(.top, DateLabelSize.topMargin)
        .frame(width: GridLayout.rail - DateLabelSize.margin * 2)
        .padding(.leading, DateLabelSize.margin * 2)
        .visualEffect { label, geometry in
            let top = geometry.frame(in: .scrollView(axis: .vertical)).minY
            let moved = min(max(-top, 0), dayHeight - height)
            return label.offset(y: moved).opacity(1 + (top + moved) / Self.fade)
        }
        .accessibilityHidden(true)
    }
}

/// 날짜의 크기. 글자를 크게 해도 한 줄뿐인 날의 높이와 띠의 너비를 넘지 않는다.
nonisolated struct DateLabelSize: Equatable {
    let number: CGFloat
    let name: CGFloat
    let nameHeight: CGFloat
    let gap: CGFloat

    static let margin: CGFloat = 2
    static let topMargin: CGFloat = 1
    // 글자를 키우지 않은 크기.
    private static let plainNumber: CGFloat = 30
    private static let plainName: CGFloat = 12
    private static let plainNameHeight: CGFloat = 17

    var height: CGFloat { Self.topMargin + number + gap + nameHeight }

    /// [widest] 는 글자를 키우지 않은 가장 넓은 글의 너비다.
    init(cell: CGFloat, textScale: CGFloat, widest: CGFloat) {
        let room = cell - Self.topMargin
        let scale = min(textScale, room / (Self.plainNumber + Self.plainNameHeight), (GridLayout.rail - Self.margin * 2) / widest)
        number = Self.plainNumber * scale
        name = Self.plainName * scale
        nameHeight = Self.plainNameHeight * scale
        // 칸이 작으면 여기부터 줄인다.
        gap = min(8 * scale, room - number - nameHeight)
    }

    @MainActor static let widestText: CGFloat = {
        // 이 글꼴의 숫자는 너비가 저마다 다르다.
        let numbers = (1...31).map { width("\($0)", UIFont(name: Font.dateNumberName, size: plainNumber)) }
        let names = Calendar.current.shortWeekdaySymbols.map { width($0, .systemFont(ofSize: plainName, weight: .semibold)) }
        return (numbers + names).max() ?? 1
    }()

    private static func width(_ text: String, _ font: UIFont?) -> CGFloat {
        (text as NSString).size(withAttributes: font.map { [.font: $0] }).width.rounded(.up)
    }
}
