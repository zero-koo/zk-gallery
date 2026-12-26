import SwiftUI

/// 한 달의 머리글과 날짜 칸. 넘기는 동안 바뀌지 않은 달은 다시 그리지 않게 견줄 수 있다.
struct MonthView: View, Equatable {
    let layout: CalendarLayout
    let index: Int
    let library: any PhotoLibrary
    let onOpen: (Day) -> Void

    private var month: PhotoCalendar.Month { layout.calendar.months[index] }

    var body: some View {
        let calendar = layout.calendar.calendar
        let today = layout.calendar.photos.today
        let todayNumber = calendar.isDate(today, equalTo: month.start, toGranularity: .month) ? calendar.component(.day, from: today) : 0
        VStack(spacing: 0) {
            if index > 0 {
                let above = layout.calendar.months[index - 1].start
                MonthHeader(month: month, showsYear: !calendar.isDate(month.start, equalTo: above, toGranularity: .year))
                    .frame(height: layout.header(ofMonth: index), alignment: .bottom)
            }
            ForEach(0..<month.weeks, id: \.self) { week in
                let days = (0..<7).map { month.day(week: week, column: $0) }
                let isThisWeek = days.contains(todayNumber)
                HStack(spacing: 0) {
                    ForEach(Array(days.enumerated()), id: \.offset) { _, day in
                        Group {
                            if let day { cell(day, isToday: day == todayNumber) } else { Color.clear }
                        }
                        .frame(width: layout.cell.width, height: layout.cell.height)
                    }
                }
                // 오늘의 물방울이 옆 칸의 사진에 덮이지 않게 한다.
                .zIndex(isThisWeek ? 1 : 0)
            }
        }
        .frame(maxWidth: .infinity)
    }

    private func date(of day: Int) -> Date {
        layout.calendar.calendar.date(byAdding: .day, value: day - 1, to: month.start) ?? month.start
    }

    private func cell(_ day: Int, isToday: Bool) -> some View {
        let date = date(of: day)
        return DayCell(
            number: day,
            date: date,
            photos: layout.calendar.photos.photos[month.days[day] ?? 0..<0],
            isToday: isToday,
            size: layout.cell,
            library: library,
            onOpen: { onOpen(Day(date, in: layout.calendar.calendar)) }
        )
        .zIndex(isToday ? 1 : 0)
    }

    nonisolated static func == (one: Self, other: Self) -> Bool {
        one.index == other.index && one.layout == other.layout
    }
}

extension PhotoCalendar.Month {
    /// 「2026년 · 132장」. 사진이 없으면 장수를 적지 않는다.
    func summary(withYear: Bool) -> String {
        [
            withYear ? start.formatted(.dateTime.year()) : nil,
            photoCount > 0 ? String(localized: .photoCount(photoCount)) : nil,
        ].compactMap(\.self).joined(separator: " · ")
    }
}

/// [MonthHeader] 의 높이. 달을 놓기 전에 자리를 셈하는 데 쓴다.
struct MonthHeaderHeight: DynamicProperty {
    @ScaledMetric(relativeTo: .title2) private var nameLine = 28
    @ScaledMetric(relativeTo: .subheadline) private var countLine = 20
    @Environment(\.dynamicTypeSize) private var textSize

    var value: CGFloat { 28 + nameLine + (textSize.isAccessibilitySize ? countLine : 0) }
}

/// 달의 이름과 장수. 화면 낭독기는 「5월, 132장」으로 한 번에 읽는다.
private struct MonthHeader: View {
    let month: PhotoCalendar.Month
    /// 바로 위의 달과 해가 다르다.
    let showsYear: Bool
    @Environment(\.dynamicTypeSize) private var textSize

    private var spoken: String {
        [month.start.formatted(.dateTime.month(.wide)), month.summary(withYear: showsYear)].filter { !$0.isEmpty }.joined(separator: ", ")
    }

    var body: some View {
        // 글자가 크면 두 줄로 나누고, 장수가 한 줄에 들어가게 해를 뺀다.
        let isLarge = textSize.isAccessibilitySize
        let layout =
            isLarge
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 0)) : AnyLayout(HStackLayout(alignment: .firstTextBaseline))
        layout {
            Text(month.start, format: .dateTime.month(.wide))
                .textRole(.headlineSmall)
                .foregroundStyle(month.days.isEmpty ? .onSurfaceVariant : .onSurface)
                .frame(maxWidth: .infinity, alignment: .leading)
            Text(verbatim: month.summary(withYear: showsYear && !isLarge))
                .textRole(.bodyMedium)
                .foregroundStyle(.onSurfaceVariant)
        }
        .lineLimit(1)
        .padding(.horizontal, 16)
        .padding(.bottom, 6)
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: spoken))
        .accessibilityAddTraits(.isHeader)
    }
}

/// 날짜 하나. 사진이 있으면 그날의 표지 위에 날짜를 적고, 누르면 그날의 격자를 연다.
private struct DayCell: View {
    let number: Int
    let date: Date
    let photos: ArraySlice<Photo>
    let isToday: Bool
    let size: CGSize
    let library: any PhotoLibrary
    let onOpen: () -> Void
    @ScaledMetric(relativeTo: .body) private var largestNumber = 18

    private static let margin: CGFloat = 3
    private static let numberMargin: CGFloat = 3
    /// 오늘의 물방울이 칸 밖으로 나온 만큼.
    private static let overhang: CGFloat = 5

    var body: some View {
        if let cover = photos.first {
            Button(action: onOpen) { photo(cover) }
                .buttonStyle(DayButtonStyle())
                .accessibilityLabel(Text(.dayWithPhotos(spokenDate, photos.count)))
                .accessibilityValue(isToday ? Text(.today) : Text(verbatim: ""))
        } else {
            empty
                .accessibilityElement()
                .accessibilityLabel(Text(.dayWithoutPhotos(spokenDate)))
                .accessibilityValue(isToday ? Text(.today) : Text(verbatim: ""))
        }
    }

    private var spokenDate: String { date.formatted(date: .complete, time: .omitted) }

    private func photo(_ cover: Photo) -> some View {
        let out = isToday ? Self.overhang : 0
        let shape = RoundedRectangle(cornerRadius: isToday ? 26 : 20)
        return PhotoThumbnail(photo: cover, side: max(size.width, size.height), library: library)
            .overlay(alignment: .bottom) { shade.frame(height: (numberSize + Self.numberMargin + out) * 1.42) }
            .clipShape(shape)
            .overlay { if isToday { Color.clear.glassEffect(.clear, in: shape) } }
            .padding(-out)
            .overlay(alignment: .bottom) { numberText.foregroundStyle(.white) }
            .padding(Self.margin)
            .contentShape(.rect)
    }

    private var empty: some View {
        Color.clear
            .overlay {
                if isToday {
                    Color.clear.glassEffect(.regular, in: .rect(cornerRadius: 26)).padding(-Self.overhang)
                }
            }
            .overlay(alignment: .bottom) { numberText.foregroundStyle(isToday ? .accent : .onSurfaceVariant) }
            .padding(Self.margin)
    }

    private var numberText: some View {
        Text(verbatim: "\(number)")
            .font(.custom(Font.dateNumberName, fixedSize: numberSize))
            .fixedSize()
            .padding(.bottom, Self.numberMargin)
    }

    /// 칸은 글자를 따라 커지지 않으므로 두 자리가 들어갈 때까지만 키운다.
    private var numberSize: CGFloat { min(largestNumber, (min(size.width, size.height) - Self.margin * 2) * 0.8) }

    /// 사진의 밝기를 알 수 없으므로 숫자가 놓이는 높이까지 어둡게 하고 그 위에서 옅어진다.
    private var shade: some View {
        LinearGradient(
            stops: [
                .init(color: .clear, location: 0), .init(color: .black.opacity(0.6), location: 0.3),
                .init(color: .black.opacity(0.7), location: 1),
            ],
            startPoint: .top, endPoint: .bottom
        )
    }
}

private struct DayButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.opacity(configuration.isPressed ? 0.6 : 1)
    }
}
