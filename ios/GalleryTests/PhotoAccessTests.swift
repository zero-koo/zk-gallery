import Photos
import Testing

@testable import Gallery

struct PhotoAccessTests {
    @Test(arguments: [
        (PHAuthorizationStatus.notDetermined, PhotoAccess.notAsked),
        (.authorized, .full),
        (.limited, .partial),
        (.denied, .denied),
        (.restricted, .restricted),
    ])
    func followsTheSystemStatus(status: PHAuthorizationStatus, access: PhotoAccess) {
        #expect(PhotoAccess(status) == access)
    }
}
