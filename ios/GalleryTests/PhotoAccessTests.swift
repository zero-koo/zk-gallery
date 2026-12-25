import Photos
import Testing

@testable import Gallery

struct PhotoAccessTests {
    @Test(arguments: [
        (PHAuthorizationStatus.notDetermined, PhotoAccess.notAsked),
        (.authorized, .full),
        (.limited, .partial(picked: 12)),
        (.denied, .denied),
        (.restricted, .restricted),
    ])
    func followsTheSystemStatus(status: PHAuthorizationStatus, access: PhotoAccess) {
        #expect(PhotoAccess(status) { 12 } == access)
    }

    /// 묻기 전에 사진을 읽으면 시스템이 권한 창을 스스로 띄운다.
    @Test(arguments: [PHAuthorizationStatus.notDetermined, .authorized, .denied, .restricted])
    func readsPhotosOnlyWithPartialAccess(status: PHAuthorizationStatus) {
        _ = PhotoAccess(status) {
            Issue.record("read photos")
            return 0
        }
    }
}
