# 네트워크가 없다는 약속을 빌드가 지킨다

> [ADR 0024](0024-only-the-map-uses-the-internet.md) 과 [ADR 0034](0034-ads-at-the-top-and-one-purchase-removes-them.md) 이 약속을 바꿨다. 이제 지도와 광고, 광고 없애기의 결제에 인터넷을 쓴다. 의도로 두지 않고 검사로 막는다는 것과 아래의 나머지는 지금도 맞다.

"사진이 기기를 떠나지 않는다"가 이 앱의 약속이고, 근거는 `INTERNET` 권한이 없는 것이다. 의존성 하나가 권한을 끌어오면 약속이 조용히 깨진다. 그래서 의도로 두지 않고 검사로 막는다. 분석, 원격 오류 보고, 서버 기능은 두지 않는다.

- 합친 매니페스트의 권한이 허락한 목록과 다르면 `check*Permissions` 가 실패한다. 처음에는 `INTERNET` 만 막았다.
- 설치된 앱에 위치와 쓰기 권한이 없는지 기기 테스트가 다시 본다.
- lint `BannedNetworkApi` 가 네트워크 라이브러리의 import 를 막고, 규칙이 실제로 걸리는지 스스로 시험한다(D8).
- 디버그 앱은 StrictMode 위반에 죽는다.
- `network_security_config` 는 믿는 인증서를 비우고 평문을 막는다. 지금은 구글의 주소만 믿는다.
- 백업과 기기 옮기기에서 데이터베이스, 설정, 캐시를 뺀다(`allowBackup=false`, `data_extraction_rules`). 클라우드 백업과 기기 옮기기는 규칙이 따로라 둘 다 적는다.
- 릴리스 앱에서 밖에 연 액티비티는 실행 화면과, 다른 앱에서 누른 사진을 받는 화면([ADR 0028](0028-photos-other-apps-hand-over-open-in-their-own-activity.md))이다. WorkManager 와 ProfileInstaller 의 구성 요소는 시스템 권한이 막는다. 인텐트 필터나 딥링크를 더하려면 다른 앱이 무엇을 넘길 수 있는지 먼저 따진다. 디버그 앱에는 LeakCanary 와 Compose 테스트의 액티비티가 더 있다.

- 권한은 사진 읽기와 사진을 찍은 곳 읽기([ADR 0022](0022-places-are-read-only-while-turned-on.md))만 직접 선언한다. `RECEIVE_BOOT_COMPLETED` 도 매니페스트에 있는데, 광고 SDK 가 지우는 것을 남기려는 것이다(ADR 0034). `WRITE_EXTERNAL_STORAGE` 는 라이브러리가 넣어도 지운다. 지우기는 MediaStore 의 요청으로 하므로 필요 없다. 알림과 기기 위치도 쓰지 않아 선언하지 않는다.
- WorkManager 가 `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` 를 더한다. 연결 상태를 묻는 권한이지 연결하는 권한이 아니어서 받아들인다.

## 고르지 않은 것

- **테스트 APK 의 매니페스트 검사.** 다른 패키지라서 앱의 권한을 바꾸지 않는다. AGP 도 그 매니페스트를 공개 API 로 주지 않는다. 성능을 재는 앱(`:benchmark`)도 같다. Macrobenchmark 가 기기 안의 자기 서버와 주고받으려고 `INTERNET` 을 더하지만, 스토어에 올리지 않고 재고 나면 지운다.
- **의존성 목록을 지키는 플러그인(dependencyGuard).** 권한은 합친 매니페스트에서 모두 드러나므로 두지 않는다.
