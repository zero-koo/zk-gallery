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
    /// 큰 제목이 접힐 때까지 남은 높이(`TitleFold`). 제목이 늘 작은 화면이면 0 이다.
    var fold: CGFloat = 0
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
                fold: fold,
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
    let fold: CGFloat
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
    /// 창이 커져 사진이 다 들어간 동안에는 높이가 0 이고, 창을 다시 줄이면 그 사진으로 돌아간다.
    /// 사용자나 앱이 넘길 때만 다시 잡는다. 다시 놓는 동안 시스템이 스쳐 가는 자리는 잡지 않는다.
    @State private var kept: (held: HeldPhoto, offset: CGFloat)?

    private static let step: CGFloat = 120
    /// 화면 밖에 미리 놓는 높이.
    private static let ahead: CGFloat = 360

    var body: some View {
        ScrollView {
            cells
                .frame(height: layout.height, alignment: .top)
                .background { ScrollMark(scroll: scroll) }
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
            } else if isResized, !scroll.isScrolling {
                // 화면을 돌리면 제목의 높이가 뒤늦게 바뀐다.
                stay(in: layout)
            } else if scroll.isScrolling {
                hold(at: place.offset)
                follow(place.offset)
            } else {
                scroll.onSettled { follow(scroll.place.offset) }
            }
        }
        .onScrollPhaseChange { _, phase, context in
            // 멈춘 자리는 멈췄다고 알린 뒤에 올 때가 있다.
            if phase == .idle, scroll.isMoving {
                let offset = GridScroll.Place(context.geometry).offset
                hold(at: offset)
                follow(offset)
            }
            scroll.isMoving = phase != .idle
        }
        .onChange(of: fold) { if !scroll.isScrolling { stay(in: layout) } }
        .onChange(of: opened) {
            if let opened {
                reveal(opened)
            } else if abs(scroll.place.offset - (kept?.offset ?? 0)) >= 1 {
                // 연 사진의 칸이 보이게 옮겨 둔 자리를 이제 보고 있다.
                hold(at: scroll.place.offset)
            }
        }
        .onChange(of: layout) { old, new in
            if old.cell != new.cell {
                // 끌어 고르던 손가락도 뗀 것으로 친다. 돌리기 전의 자리로 셈하면 끝에 닿은 줄 알고 저절로 넘어간다.
                drag = nil
                scroll.letGo()
            }
            keepPlace(from: old, to: new)
        }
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
                go(to: $0)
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
        scroll.cancelSettling()
        let steps = Int((max(offset, 0) / Self.step).rounded(.down))
        if steps != self.steps { self.steps = steps }
        guard let seenMonth else { return }
        let day = layout.photos.days[layout.day(at: offset)].date
        let month = Calendar.current.dateInterval(of: .month, for: day)?.start
        if month != seenMonth.wrappedValue { seenMonth.wrappedValue = month }
    }

    // MARK: 고르기

    private func press(at point: CGPoint) {
        guard pinch == nil, let place = layout.photo(under: point) else { return }
        press(layout.photos.photos[place].id)
    }

    private func press(_ photo: Photo.ID) {
        guard !page.isClosing else { return }
        if let selection, selection.isOn { selection.toggle(photo) } else { onOpen(photo) }
    }

    private func startDrag(at point: CGPoint) {
        guard let selection, pinch == nil, let place = layout.photo(under: point) else { return }
        let photo = layout.photos.photos[place].id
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
            let next = min(max(offset + speed * passed, 0), max(layout.height - viewport, 0))
            if next != offset { go(to: next) }
            offset = next
            chooseDragged(at: offset)
        }
    }

    // MARK: 보던 자리

    private func hold(at offset: CGFloat) {
        guard offset > 0 else { return keepTop() }
        if let kept, abs(kept.offset - offset) < 1 { return }
        kept = (layout.hold(at: CGPoint(x: layout.leading, y: 0), offset: offset), offset)
        keptPlace.keep(kept?.held)
    }

    private func keepTop() {
        kept = nil
        keptPlace.keep(nil)
    }

    /// 사진이나 칸의 크기가 바뀌어도 맨 위에 보이던 사진을 같은 높이에 둔다. 맨 위를 보고 있었으면 새 사진이 보이게 맨 위에 둔다.
    private func keepPlace(from old: GridLayout, to new: GridLayout) {
        guard let held = pinch?.held ?? kept?.held else { return stay(in: new) }
        // 다 들어가 맨 위가 보이는 동안 맨 위에 새 사진이 오거나 넘치게 되면, 보이던 맨 위에 머문다.
        if pinch == nil, kept?.offset == 0, old.photos != new.photos,
            new.height > viewport || old.photos.place(of: new.photos.photos[0].id) == nil
        {
            keepTop()
            return stay(in: new)
        }
        keep(held, in: new)
        if pinch != nil, old.cell != new.cell {
            // 보이던 크기에서 이어서 제 크기로 돌아간다.
            pinch?.scale *= old.cell / new.cell
            Task { settle() }
        }
    }

    /// 창이나 제목의 크기가 바뀌어도 보던 자리에 둔다.
    private func stay(in layout: GridLayout) {
        if let kept {
            keep(kept.held, in: layout)
        } else if opened != nil {
            // 연 사진의 칸을 보이려고 넘겨 두었으면 되돌아가야 한다.
            move(to: 0, in: layout)
        } else {
            follow(scroll.place.offset)
        }
    }

    private func keep(_ held: HeldPhoto, in layout: GridLayout) {
        guard let wanted = layout.offset(for: held) else { return follow(scroll.place.offset) }
        let offset = reachable(wanted, in: layout)
        let isGone = layout.photos.place(of: held.photo.id) == nil
        if offset > 0 {
            kept = (isGone ? layout.hold(at: CGPoint(x: layout.leading, y: 0), offset: offset) : held, offset)
            keptPlace.keep(kept?.held)
        } else {
            kept = pinch == nil ? (held, 0) : nil
            // 다시 켜면 그사이에 온 사진이 보이게 맨 위에서 연다.
            keptPlace.keep(nil)
        }
        move(to: offset, in: layout)
    }

    /// 큰 제목을 접고 나서 넘길 수 있는 만큼. 접으면 다 들어가는 격자는 0 이다.
    private func reachable(_ offset: CGFloat, in layout: GridLayout) -> CGFloat {
        min(max(offset, 0), max(layout.height - viewport - fold, 0))
    }

    /// 전체 화면을 연 사진이 거기서 보이지 않으면 그 사진이 가운데로 오게 넘긴다. 돌아올 칸이다.
    private func move(to offset: CGFloat, in layout: GridLayout) {
        let place = opened.flatMap { self.offset(showing: $0, from: offset, in: layout) } ?? offset
        // 큰 제목이 접힐 만큼 넘기지 않으면 시스템은 제목을 편 채 흐리고 사진만 올린다. 접히면 높이가 바뀌어 제자리에 다시 놓인다.
        let next = place > 0 ? max(place, fold) : 0
        if next != scroll.place.offset { position.scrollTo(y: next) }
        follow(next)
    }

    /// [offset] 만큼 넘겨서는 보이지 않는 사진이 가운데로 올 자리. 보이면 nil 이다.
    private func offset(showing id: Photo.ID, from offset: CGFloat, in layout: GridLayout) -> CGFloat? {
        guard let photo = layout.photos.place(of: id) else { return nil }
        let top = layout.origin(of: photo).y
        guard top < offset || top + layout.cell > offset + viewport else { return nil }
        return reachable(top - (viewport - layout.cell) / 2, in: layout)
    }

    private func reveal(_ id: Photo.ID) {
        guard let offset = offset(showing: id, from: scroll.place.offset, in: layout) else { return }
        hold(at: offset)
        move(to: offset, in: layout)
    }

    private func go(to offset: CGFloat) {
        hold(at: offset)
        position.scrollTo(y: offset)
        follow(offset)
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

/// 넘기는 동안 바뀌는 값과, 넘기던 것을 멈추는 일. 칸을 다시 놓지 않게, 읽는 화면만 다시 그린다.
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
    /// 손가락을 대고 넘기거나, 튕겨서 넘어가고 있는지.
    var isMoving = false
    @ObservationIgnored private var settling: Task<Void, Never>?
    @ObservationIgnored fileprivate weak var mark: UIView?

    /// 사용자가 넘기고 있는지. 상태 표시줄을 눌러 맨 위로 갈 때는 `isMoving` 이 거짓이다(iOS 26.5).
    var isScrolling: Bool { isMoving || view?.isScrollAnimating == true }

    /// 사용자가 넘기지 않았는데 옮겨진 자리에 머물면 [follow] 한다. 화면을 돌리는 동안 시스템이 스쳐 가는 자리마다 칸을 다시 놓으면
    /// 움직임이 끝났다고 시스템이 알리지 않을 때가 있다(iOS 26.5 시뮬레이터).
    func onSettled(follow: @escaping () -> Void) {
        settling?.cancel()
        settling = Task {
            try? await Task.sleep(for: .milliseconds(300))
            if !Task.isCancelled, !isScrolling { follow() }
        }
    }

    /// 칸을 새로 놓았으면 그 전의 배치로 셈할 것을 거둔다.
    func cancelSettling() { settling?.cancel() }

    private var view: UIScrollView? {
        sequence(first: mark, next: { $0?.superview }).lazy.compactMap { $0 as? UIScrollView }.first
    }

    /// 칸이나 창의 크기가 바뀌면 넘기던 손가락을 뗀 것으로 친다. 두면 시스템이 돌린 뒤에도 손가락을 쫓아 엉뚱한 곳으로 넘긴다(iOS 26.5).
    func letGo() {
        // 시스템은 조금 뒤에 알린다. 그 사이에 옮긴 자리를 사용자가 넘긴 것으로 치지 않는다.
        isMoving = false
        guard let view, view.isTracking else { return }
        view.stopScrollingAndZooming()
        // 멈추기만 하면 손가락이 더 움직일 때 다시 쫓는다.
        view.panGestureRecognizer.isEnabled = false
        view.panGestureRecognizer.isEnabled = true
    }
}

/// 넘어가는 것의 안에 두는 보이지 않는 자리.
struct ScrollMark: UIViewRepresentable {
    let scroll: GridScroll

    func makeUIView(context _: Context) -> UIView {
        let mark = UIView()
        mark.isUserInteractionEnabled = false
        scroll.mark = mark
        return mark
    }

    func updateUIView(_: UIView, context _: Context) {}
}
