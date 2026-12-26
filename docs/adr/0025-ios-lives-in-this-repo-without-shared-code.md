# iOS 앱은 이 레포에 두고 코드는 나누지 않는다

iOS 앱은 새 레포가 아니라 이 레포의 `ios/` 에 둔다. 코드는 Swift 로 따로 쓴다. 함께 쓰는 것은 용어(`CONTEXT.md`), 모양(`DESIGN.md`), 정한 것(`docs/adr`), 스펙(`docs/specs`)이다. 2026-12-26 에 오너가 정했다.

같은 화면을 두 번 만드는 일이라 가장 어긋나기 쉬운 것은 코드가 아니라 말과 기준이다. 한 레포에 두면 안드로이드의 동작을 바꾸는 PR 에서 iOS 스펙도 함께 고칠 수 있다. 코드는 나눌 것이 적다. 앱의 대부분이 사진 저장소를 읽고, 그림을 줄이고, 화면을 그리는 일인데 셋 다 플랫폼의 것을 쓴다. 남는 셈은 날짜로 나누기와 지도의 묶음 정도다.

- 두 앱은 저마다 빌드한다. Gradle 은 `ios/` 를 모르고, Xcode 프로젝트는 안드로이드의 코드를 읽지 않는다.
- iOS 스펙은 [ios-v1.md](../specs/ios-v1.md) 이다. 안드로이드와 다른 것만 적고 나머지는 [v1.md](../specs/v1.md) 를 가리킨다.
- 한쪽에만 맞는 ADR 은 제목이나 첫 문단에 플랫폼을 적는다. 이 번호보다 앞의 것 가운데 iOS 에도 맞는 것은 [표](../specs/ios-v1.md#안드로이드의-adr-가운데-맞는-것)에 있다.

## 고르지 않은 것

- **새 레포.** 용어와 디자인을 베끼거나 서브모듈로 묶어야 한다.
- **Kotlin Multiplatform 으로 셈을 나누기.** 나눌 코드보다 Swift 와 잇는 빌드가 더 크다.
- **Compose Multiplatform 이나 Flutter 로 화면까지 나누기.** 오너가 유리와 움직임은 애플의 것으로 정했다.

## 따라오는 것

- 날짜와 묶음의 규칙을 두 번 쓰고 두 번 시험한다. 규칙을 바꾸는 PR 은 다른 쪽을 함께 고치거나, 티켓과 스펙에 남긴다.
- 검사는 바뀐 쪽만 돌아야 한다. 이 결정 때의 필수 검사 다섯은 모두 안드로이드의 것이었고, 지금은 `ios` 까지 여섯이다. 워크플로 전체를 경로로 거르면 필수 검사가 「기다림」에 남아 머지를 막고, 작업(job)을 조건으로 건너뛰면 성공으로 친다([GitHub 문서](https://docs.github.com/en/pull-requests/collaborating-with-pull-requests/collaborating-on-repositories-with-code-quality-features/troubleshooting-required-status-checks)). matrix 로 이름을 만드는 작업은 통째로 건너뛰면 그 이름의 검사가 생기지 않는다. 그래서 안드로이드의 작업은 늘 띄우고 단계만 건너뛰며, iOS 는 조각을 통째로 건너뛰고 결과를 모으는 `ios` 가 통과시킨다([ADR 0029](0029-ios-check-runs-on-two-macs.md)). 어느 쪽인지 모르는 파일이 있거나 바뀐 파일을 알아내지 못하면 둘 다 검사한다. main 과, base 가 main 이 아닌 PR 에서도 둘 다 돈다.
