import SwiftUI

/// 날마다 한 덩어리로 이은 사진과, 그 왼쪽의 날짜.
struct PhotoGrid: View {
    let photos: PhotosByDay
    let library: any PhotoLibrary
    /// 여러 장을 고르지 않는 격자면 nil 이다.
    let selection: Selection?
    /// 제목 아래에 보이는 첫 사진의 달을 적는 곳. 하루뿐인 격자면 nil 이고, 날짜와 달을 보이지 않는다.
    let seenMonth: Binding<Date?>?
    /// 전체 화면으로 보고 있는 사진. 돌아올 칸이 화면에 있게 그 자리로 넘긴다.
    let opened: Photo.ID?
    /// 전체 화면이 커져 나올 칸을 찾는 곳.
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void
    @Environment(Settings.self) private var settings

    var body: some View {
        GeometryReader { window in
            let isWide = window.size.width >= Columns.wideWindow
            let columns = isWide ? \Settings.Values.wideColumns : \.narrowColumns
            LaidGrid(
                layout: GridLayout(
                    photos: photos, columns: settings.values[keyPath: columns], width: window.size.width, showsDates: seenMonth != nil),
                library: library,
                selection: selection,
                choices: Columns.choices(isWide: isWide),
                onChooseColumns: { settings.values[keyPath: columns] = $0 },
                seenMonth: seenMonth,
                opened: opened,
                cellSpace: cellSpace,
                keptPlace: keptPlace,
                onOpen: onOpen
            )
        }
    }
}

/// 보이는 칸만 셈한 자리에 놓는다. LazyVGrid 는 놓지 않은 줄의 높이를 어림해서, 멀리 넘기거나 다시 놓을 때 보던 자리를 잃는다.
private struct LaidGrid: View {
    let layout: GridLayout
    let library: any PhotoLibrary
    let selection: Selection?
    let choices: [Int]
    let onChooseColumns: (Int) -> Void
    let seenMonth: Binding<Date?>?
    let opened: Photo.ID?
    let cellSpace: Namespace.ID
    let keptPlace: KeptPlace<HeldPhoto>
    let onOpen: (Photo.ID) -> Void

    @State private var page = ClosingPage()
    @State private var scroll = GridScroll()
    @State private var position = ScrollPosition()
    @State private var pinch: Pinch?
    @GestureState private var isPinching = false
    @State private var drag: DragSelect?
    /// 넘긴 높이를 [step] 으로 끊은 것. 이것이 바뀔 때만 칸을 다시 놓는다.
    @State private var steps = 0
    /// `scroll.place` 를 읽으면 넘길 때마다 칸을 다시 놓게 되어 높이만 따로 둔다.
    @State private var viewport: CGFloat = 0
    /// 맨 위에 보이는 사진과, 그것이 제 높이에 있는 동안의 넘긴 높이. 맨 위를 보고 있으면 nil 이다.
    /// 다시 놓은 뒤로 넘기지 않았으면 그대로 둔다. 다시 잡으면 화면을 돌릴 때마다 조금씩 밀린다.
    @State private var kept: (held: HeldPhoto, offset: CGFloat)?

    private static let step: CGFloat = 120
    /// 화면 밖에 미리 놓는 높이.
    private static let ahead: CGFloat = 360

    var body: some View {
        ScrollView {
            cells
                .frame(height: layout.height, alignment: .top)
                .scaleEffect(pinch?.scale ?? 1, anchor: pinchAnchor)
                .contentShape(.rect)
                .simultaneousGesture(pinchGesture)
                .gesture(Tap(onTap: press))
                .gesture(LongPressDrag(isEnabled: selection != nil, onStart: startDrag, onMove: moveDrag, onEnd: { drag = nil }))
        }
        .background { ClosingPageMark(page: page) }
        .scrollPosition($position)
        .scrollDisabled(pinch?.isTouching == true || drag != nil)
        .scrollIndicators(.hidden)
        .onScrollGeometryChange(for: GridScroll.Place.self) {
            GridScroll.Place($0)
        } action: { old, place in
            scroll.place = place
            viewport = place.viewport
            let isResized = old.top != place.top || old.viewport != place.viewport
            if place.viewport > 0, let restored = keptPlace.takeRestored() {
                keep(restored, in: layout)
            } else if isResized, !scroll.isMoving, let kept {
                // 화면을 돌리면 제목의 높이가 뒤늦게 바뀐다.
                keep(kept.held, in: layout)
            } else {
                hold(at: place.offset)
                follow(place.offset)
            }
        }
        .onScrollPhaseChange { _, phase in scroll.isMoving = phase != .idle }
        .onChange(of: opened) { if let opened { reveal(opened) } }
        .onChange(of: layout) { old, new in keepPlace(from: old, to: new) }
        .onChange(of: isPinching) {
            // 시스템이 손짓을 거두어 가면 onEnded 가 오지 않는다.
            if !isPinching, pinch?.isTouching == true {
                pinch?.isTouching = false
                settle()
            }
        }
        .task(id: drag != nil) { await scrollWhileDragging() }
        .sensoryFeedback(.selection, trigger: selection?.chosen?.count ?? 0) { _, _ in drag != nil }
        .overlay(alignment: .topTrailing) {
            FastScroller(height: layout.height, scroll: scroll) { offset in
                seenMonth == nil ? nil : layout.photos.days[layout.day(at: offset)].date
            } onScroll: {
                position.scrollTo(y: $0)
            }
        }
    }

    private var cells: some View {
        // 오므리면 화면 밖에 있던 칸까지 보인다.
        let ahead = Self.ahead + (pinch == nil ? 0 : viewport)
        let top = CGFloat(steps) * Self.step
        let seen = layout.photos(from: top - ahead, to: top + Self.step + viewport + ahead)
        let photos = layout.photos
        let chosen = selection?.chosen
        return ZStack(alignment: .topLeading) {
            Color.clear
            if seenMonth != nil {
                ForEach(photos.day(of: seen.lowerBound)...photos.day(of: seen.upperBound - 1), id: \.self) { day in
                    DateLabel(
                        date: photos.days[day].date,
                        isToday: photos.days[day].date == photos.today,
                        dayHeight: layout.height(ofDay: day),
                        cell: layout.cell
                    )
                    .offset(y: layout.top(ofDay: day))
                }
            }
            ForEach(Array(zip(seen, photos.photos[seen])), id: \.1.id) { index, photo in
                let inDay = photos.days[photos.day(of: index)].photos
                let origin = layout.origin(of: index)
                PhotoCell(
                    photo: photo,
                    side: layout.cell,
                    corners: .init(index: index - inDay.lowerBound, count: inDay.count, columns: layout.columns),
                    library: library,
                    isChosen: chosen?.contains(photo.id)
                )
                .equatable()
                .matchedTransitionSource(id: photo.id, in: cellSpace)
                .accessibilityAction { press(photo.id) }
                .accessibilityActions {
                    if let selection, chosen == nil {
                        Button {
                            selection.toggle(photo.id)
                        } label: {
                            Text(.select)
                        }
                    }
                }
                .offset(x: origin.x, y: origin.y)
            }
        }
    }

    private func follow(_ offset: CGFloat) {
        let steps = Int((max(offset, 0) / Self.step).rounded(.down))
        if steps != self.steps { self.steps = steps }
        guard let seenMonth else { return }
        let day = layout.photos.days[layout.day(at: offset)].date
        let month = Calendar.current.dateInterval(of: .month, for: day)?.start
        if month != seenMonth.wrappedValue { seenMonth.wrappedValue = month }
    }

    // MARK: 고르기

    private func press(at point: CGPoint) {
        guard pinch == nil, let photo = photo(at: point) else { return }
        press(photo)
    }

    private func photo(at point: CGPoint) -> Photo.ID? {
        let place = layout.photo(at: point)
        let cell = CGRect(origin: layout.origin(of: place), size: CGSize(width: layout.cell, height: layout.cell))
        return cell.contains(point) ? layout.photos.photos[place].id : nil
    }

    private func press(_ photo: Photo.ID) {
        guard !page.isClosing else { return }
        if let selection, selection.isOn { selection.toggle(photo) } else { onOpen(photo) }
    }

    private func startDrag(at point: CGPoint) {
        guard let selection, pinch == nil, let photo = photo(at: point) else { return }
        drag = DragSelect(from: photo, base: selection.chosen ?? [], finger: scroll.place.onScreen(point))
        chooseDragged(at: scroll.place.offset)
    }

    private func moveDrag(to point: CGPoint) {
        drag?.move(to: scroll.place.onScreen(point))
        chooseDragged(at: scroll.place.offset)
    }

    private func chooseDragged(at offset: CGFloat) {
        guard let drag else { return }
        let end = layout.photo(at: CGPoint(x: drag.finger.x, y: offset + drag.finger.y - scroll.place.top))
        guard end != drag.end else { return }
        self.drag?.end = end
        guard let chosen = drag.chosen(to: end, in: layout.photos) else {
            self.drag = nil
            return
        }
        selection?.choose(chosen)
    }

    /// 손가락이 멈춰 있어도 끝에 있는 동안은 넘어가며 이어 고른다.
    private func scrollWhileDragging() async {
        var offset = scroll.place.offset
        var last = ContinuousClock.now
        while let drag {
            try? await Task.sleep(for: .milliseconds(8))
            guard !Task.isCancelled else { return }
            let now = ContinuousClock.now
            let passed = last.duration(to: now) / .seconds(1)
            last = now
            let speed = drag.speed(in: viewport, below: scroll.place.top)
            guard speed != 0 else {
                offset = scroll.place.offset
                continue
            }
            offset = min(max(offset + speed * passed, 0), max(layout.height - viewport, 0))
            position.scrollTo(y: offset)
            chooseDragged(at: offset)
        }
    }

    // MARK: 보던 자리

    private func hold(at offset: CGFloat) {
        guard offset > 0 else {
            kept = nil
            keptPlace.keep(nil)
            return
        }
        if let kept, abs(kept.offset - offset) < 1 { return }
        kept = (layout.hold(at: CGPoint(x: layout.leading, y: 0), offset: offset), offset)
        keptPlace.keep(kept?.held)
    }

    /// 사진이나 칸의 크기가 바뀌어도 맨 위에 보이던 사진을 같은 높이에 둔다. 맨 위를 보고 있었으면 새 사진이 보이게 맨 위에 둔다.
    private func keepPlace(from old: GridLayout, to new: GridLayout) {
        guard let held = pinch?.held ?? kept?.held else { return follow(scroll.place.offset) }
        keep(held, in: new)
        if pinch != nil, old.cell != new.cell {
            // 보이던 크기에서 이어서 제 크기로 돌아간다.
            pinch?.scale *= old.cell / new.cell
            Task { settle() }
        }
    }

    private func keep(_ held: HeldPhoto, in layout: GridLayout) {
        guard let wanted = layout.offset(for: held) else { return follow(scroll.place.offset) }
        let offset = min(max(wanted, 0), max(layout.height - viewport, 0))
        let isGone = layout.photos.place(of: held.photo.id) == nil
        kept = offset > 0 ? (isGone ? layout.hold(at: CGPoint(x: layout.leading, y: 0), offset: offset) : held, offset) : nil
        keptPlace.keep(kept?.held)
        if offset != scroll.place.offset { position.scrollTo(y: offset) }
        follow(offset)
    }

    /// 화면 밖에 있는 사진이면 가운데로 오게 넘긴다.
    private func reveal(_ id: Photo.ID) {
        guard let photo = layout.photos.place(of: id) else { return }
        let top = layout.origin(of: photo).y
        guard top < scroll.place.offset || top + layout.cell > scroll.place.offset + viewport else { return }
        position.scrollTo(y: min(max(top - (viewport - layout.cell) / 2, 0), max(layout.height - viewport, 0)))
    }

    // MARK: 벌리고 오므리기

    /// 잡은 사진은 크기를 바꿔도 움직이지 않는다.
    private var pinchAnchor: UnitPoint {
        guard let pinch, let photo = layout.photos.place(of: pinch.held.photo.id) else { return .center }
        let y = layout.origin(of: photo).y + pinch.held.part * layout.cell
        return UnitPoint(x: pinch.x, y: y / layout.height)
    }

    /// 움직이는 동안은 그리는 크기만 바꾸고 손을 뗄 때 한 번 다시 놓는다. 움직일 때마다 다시 놓으면 끊긴다.
    private var pinchGesture: some Gesture {
        MagnifyGesture()
            .updating($isPinching) { _, isPinching, _ in isPinching = true }
            .onChanged { value in
                var pinch = pinch ?? Pinch(held: photo(at: value.startLocation), x: value.startAnchor.x)
                if !pinch.isTouching { pinch.start() }
                drag = nil
                pinch.move(to: value.magnification)
                self.pinch = pinch
            }
            .onEnded { value in
                pinch?.isTouching = false
                let next = Columns.after(pinch: value.magnification, from: layout.columns, choices: choices)
                if next == layout.columns { settle() } else { onChooseColumns(next) }
            }
    }

    private func photo(at point: CGPoint) -> HeldPhoto {
        let offset = scroll.place.offset
        return layout.hold(at: CGPoint(x: point.x, y: point.y - offset), offset: offset)
    }

    private func settle() {
        // 그 사이에 다시 잡았으면 그 손짓이 끝낼 때 한다.
        guard pinch?.isTouching == false else { return }
        withAnimation(.smooth(duration: 0.25)) {
            pinch?.scale = 1
        } completion: {
            if pinch?.isTouching == false { pinch = nil }
        }
    }
}

/// 벌리고 오므리는 동안 격자를 그리는 크기.
private struct Pinch {
    let held: HeldPhoto
    /// 두 손가락의 가운데가 격자의 너비에서 놓인 비율.
    let x: CGFloat
    var scale: CGFloat = 1
    private(set) var startScale: CGFloat = 1
    var isTouching = false

    init(held: HeldPhoto, x: CGFloat) {
        self.held = held
        self.x = x
    }

    /// 제 크기로 돌아가던 중에 다시 잡으면 보이는 대로 이어 간다.
    mutating func start() {
        isTouching = true
        startScale = scale
    }

    /// 줄일 때는 손가락보다 덜 줄여야 둘레가 덜 빈다.
    mutating func move(to fingers: CGFloat) {
        let fingers = min(max(fingers, 0.25), 3)
        scale = startScale * (fingers < 1 ? fingers.squareRoot() : fingers)
    }
}

/// 넘기는 동안 바뀌는 값. 칸을 다시 놓지 않게, 읽는 화면만 다시 그린다.
@Observable final class GridScroll {
    nonisolated struct Place: Equatable {
        /// 첫 줄의 위에서 제목 아래까지.
        var offset: CGFloat = 0
        /// 제목과 메뉴 사이의 높이.
        var viewport: CGFloat = 0
        var top: CGFloat = 0

        init() {}

        init(_ geometry: ScrollGeometry) {
            offset = geometry.contentOffset.y + geometry.contentInsets.top
            // 여백은 이미 빠져 있다.
            viewport = geometry.containerSize.height
            top = geometry.contentInsets.top
        }

        /// 격자의 점이 화면의 위에서 얼마나 내려와 있는지.
        func onScreen(_ point: CGPoint) -> CGPoint { CGPoint(x: point.x, y: point.y - offset + top) }
    }

    var place = Place()
    var isMoving = false
}
