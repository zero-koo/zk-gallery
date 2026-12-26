import SwiftUI

/// 준 자리를 채우는 사진. 그림이 오기 전에는 빈 칸이다. [side] 는 그 자리의 긴 변이다.
struct PhotoThumbnail: View {
    let photo: Photo
    let side: CGFloat
    let library: any PhotoLibrary
    @State private var image: UIImage?
    @Environment(\.displayScale) private var displayScale

    var body: some View {
        let request = Request(photo: photo.id, modified: photo.modified, side: Int((side * displayScale).rounded(.up)))
        Color(.surfaceContainer)
            .overlay {
                if let image {
                    Image(uiImage: image).resizable().scaledToFill()
                }
            }
            .clipped()
            .task(id: request) {
                for await image in library.thumbnails(of: request.photo, side: request.side) {
                    self.image = image
                }
            }
    }

    private struct Request: Equatable {
        let photo: Photo.ID
        let modified: Date?
        let side: Int
    }
}
