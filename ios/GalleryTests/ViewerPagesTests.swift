import CoreGraphics
import Testing

@testable import Gallery

struct ViewerPagesTests {
    private let photos: [Photo] = [5, 4, 3, 2].map { .taken(day: $0, hour: 1) }

    @Test func staysOnThePhotoWhenOthersChange() {
        let pages = ViewerPages(photos, current: "3-1").updated(to: [.taken(day: 9, hour: 1)] + photos.dropFirst(), deleted: [])

        #expect(pages.pages.map(\.id) == ["9-1", "4-1", "3-1", "2-1"])
        #expect(pages.seen?.photo?.id == "3-1")
    }

    @Test(arguments: [("5-1", 0), ("3-1", 2), ("2-1", 3)]) func keepsAnEmptyPageForAPhotoDeletedElsewhere(gone: String, place: Int) {
        let pages = ViewerPages(photos, current: gone).updated(to: photos.filter { $0.id != gone }, deleted: [])

        #expect(pages.pages.count == 4)
        #expect(pages.current == place)
        #expect(pages.seen == ViewerPage(id: gone, photo: nil))
    }

    @Test(arguments: [("5-1", "4-1"), ("3-1", "2-1"), ("2-1", "3-1")]) func showsTheNextPhotoAfterDeleting(gone: String, next: String) {
        // 라이브러리의 목록에는 아직 남아 있다.
        let pages = ViewerPages(photos, current: gone).updated(to: photos, deleted: [gone])

        #expect(pages.pages.count == 3)
        #expect(pages.seen?.id == next)
    }

    @Test func isEmptyAfterDeletingTheOnlyPhoto() {
        let one = [photos[0]]
        #expect(ViewerPages(one, current: "5-1").updated(to: one, deleted: ["5-1"]).seen == nil)
    }
}

struct FilmstripPlaceTests {
    @Test(arguments: [(0, 10), (30, 11), (-46, 9), (160, 14), (-900, 0), (9000, 19)]) func findsThePhotoUnderTheFinger(
        x: CGFloat, page: Int
    ) {
        #expect(FilmstripPlace.page(at: x, place: 10, count: 20) == page)
    }
}
