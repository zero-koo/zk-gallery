# AGENTS.md

기기 안의 사진만 보는 갤러리 앱이다. 사진은 기기를 떠나지 않고 인터넷은 지도와 광고, 광고 없애기의 결제에만 쓴다는 것이 이 앱의 약속이다. 사진과 이름, 찍은 곳은 광고에 넘기지 않는다.

안드로이드 앱은 레포의 루트에 있다. iOS 앱은 `ios/` 에 따로 만들고 용어, 모양, 스펙만 함께 쓴다([ADR 0025](docs/adr/0025-ios-lives-in-this-repo-without-shared-code.md)). 아래의 규칙 가운데 구글 지도, 권한, 테스트, 검사 도구, 명령, 함정은 안드로이드의 것이다. iOS 를 만들 때는 `docs/specs/ios-v1.md` 와 [iOS 의 명령과 함정](#ios)을 먼저 읽는다. iOS 는 크게 열거나 공유하는 사진의 원본이 iCloud 에만 있을 때도 인터넷을 쓴다([ADR 0027](docs/adr/0027-ios-uses-the-internet-for-the-map-and-opened-icloud-photos.md)).

## 지킬 것

- 앱의 코드에 네트워크를 넣지 않는다. 인터넷은 구글 지도, 광고, 결제의 SDK 만 쓴다. 지도 화면을 열기 전에는 지도를, 사지 않은 것을 알기 전에는 광고를 만들지 않는다. 광고는 꺼져 있고 켠 빌드에만 있다([ADR 0024](docs/adr/0024-only-the-map-uses-the-internet.md), [0034](docs/adr/0034-ads-at-the-top-and-one-purchase-removes-them.md)). 권한은 `app/build.gradle.kts` 의 목록과 같아야 한다. `check*Permissions` 가 합친 매니페스트를 본다. lint `BannedNetworkApi` 는 import 문만 본다. `java.net.URL(...)` 처럼 전체 이름으로 쓴 것은 잡지 못한다.
- 화면의 글은 문자열 리소스로 두고 다섯 언어를 함께 넣는다. 영어(`values`), 한국어, 일본어, 중국어 번체, 스페인어다. 말은 [용어표](docs/translations.md)를 따른다. 빠지면 lint 의 `MissingTranslation` 이 실패한다.
- 화면은 휴대폰 크기와 펼친 폴드 크기에서 모두 본다.
- `feature/*` 는 `core`, `data/repository`, `data/model`, `R` 만 쓰고 서로 부르지 않는다. `:konsist:test` 가 막는다.
- 테스트는 JUnit 4 로 쓴다. 시험 사진은 테스트가 만들고 지운다.
- 코드의 모양은 ktlint 가 정한다. 규칙은 `.editorconfig` 한 곳에 두고 detekt 의 모양 규칙은 켜지 않는다. 규칙은 도구끼리 부딪치거나 Compose 의 관례와 맞지 않을 때만 끄고, 까닭을 그 줄 위에 적는다.
- 커밋과 PR 제목은 `feat: `, `fix: `, `docs: `, `chore: ` 뒤에 한국어로 쓴다. 본문은 `- ` 불릿이다.
- 할 일은 zk-note 앱의 zk-gallery 프로젝트에 있다(`zk-gallery#번호`).

## 문서

일하기 전에 읽는 법은 `docs/agents/domain.md` 에 있다.

- `DESIGN.md`: 색, 글자, 모서리와 메뉴의 모양. 화면을 만들기 전에 읽는다.
- `CONTEXT.md`: 용어. 코드의 이름과 화면의 글도 이 말을 따른다.
- `docs/translations.md`: 다섯 언어의 용어와 말투. 글을 더하거나 고치기 전에 읽는다.
- `docs/adr/`: 정한 것과 이유.
- `docs/specs/v1.md`: 앞으로 만들 화면의 기준과, 지금 데이터 계층의 빈틈.
- `docs/specs/ios-v1.md`: iOS 앱의 기준. `v1.md` 와 다른 것만 있다. `v1.md` 의 동작을 바꾸면 iOS 에서도 맞는지 보고 함께 고친다.
- `docs/specs/ios-device.md`: 실제 아이폰과 아이패드가 생기면 볼 것. 시뮬레이터에서 볼 수 없는 것을 더하면 여기에 적는다.
- `docs/specs/release.md`: 출시 순서, 서명, 기기에서 볼 것, Play 의 규칙.
- `docs/specs/performance.md`: 성능을 잰 결과와 실제 기기에서 재는 법.
- `docs/store/`: 스토어 글, 개인정보처리방침, Play Console 양식의 답. 기능이나 권한, 저장하고 내보내는 것을 바꾸면 함께 고친다.
- `docs/agents/issue-tracker.md`: 할 일을 읽고 알리는 법.

## 명령

JDK 17 이상이 있어야 하고, 전체 단위 테스트에는 21 이 있어야 한다. 시스템 Java 가 낮으면 Android Studio 의 것을 쓴다.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew check assembleRelease assembleDebugAndroidTest  # 기기 테스트를 뺀 모든 검사
./gradlew ktlintFormat                               # 모든 .kt 와 .kts 의 모양을 고친다. 보기만 하려면 ktlintCheck
./gradlew testDebugUnitTest --tests '*PhotoIndexer*' # 고른 단위 테스트
./gradlew recordRoborazziDebug                       # 화면 그림을 새로 찍는다
./gradlew verifyRoborazziDebug                       # 찍어 둔 그림과 견준다
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest
ANDROID_SERIAL=emulator-5554 ./gradlew :e2e:connectedDebugAndroidTest  # 사용자 흐름만
ANDROID_SERIAL=emulator-5554 benchmark/measure.sh all  # 성능. 40분쯤 걸린다
```

코드를 보는 도구마다 맡은 일이 다르다. 모두 위의 전체 검사와 CI 에서 돌고, 경고 하나에도 실패한다.

| 도구 | 맡은 일 | 명령 | 설정 |
| --- | --- | --- | --- |
| ktlint | 코드의 모양 | `ktlintCheck`, 고치기는 `ktlintFormat` | `.editorconfig` |
| detekt | 복잡함, 이름, 놓치기 쉬운 버그, 코루틴 | `detekt` | `detekt.yml` |
| Compose Rules | `@Composable` 의 관례. detekt 안에서 돈다 | `detekt` | `detekt.yml` 의 `Compose` |
| Kotlin 컴파일러 | 타입, 낡은 API, 실험 API | 컴파일할 때마다 | `build.gradle.kts`, 빌드 스크립트는 `gradle.properties` |
| Android Lint | 안드로이드 API 와 버전, 리소스, 매니페스트 | `lint` | 켜기는 `build.gradle.kts`, 끄기는 `lint.xml` |

- 위반은 고친다. baseline 파일로 덮지 않는다. 규칙이 정말 맞지 않으면 그 자리나 설정에서 까닭과 함께 끈다.
- detekt 의 규칙을 바꾸거나 끄면 `detekt.yml` 의 그 줄 위에, 한 곳에서만 끄면 `@Suppress` 옆에 까닭을 적는다. 위반이 많다는 것은 까닭이 아니다.
- Android Lint 는 benchmark, e2e 모듈과 `app/src/benchmark` 의 매니페스트를 보지 못한다. AGP 가 그 모듈에 린트 작업을 만들지 않고, `lint` 는 디버그만 본다.
- 기기 테스트는 `ANDROID_SERIAL` 이 없으면 실패한다. 끝나면 그 기기의 앱과 앱 데이터를 지우니 실제 기기를 고르지 않는다.
- 화면 그림은 `app/src/test/snapshots/` 에 두고 커밋한다. 맥에서 찍은 그림이 CI 의 리눅스에서도 맞는다. 크기는 `support/Screens.kt` 의 `PHONE`, `FOLDED`, `UNFOLDED` 를 쓴다.
- 다른 일과 함께 돌릴 때는 `--max-workers=4 -Dorg.gradle.jvmargs=-Xmx3g` 로 낮춘다.

## CI

base 가 main 인 PR 에서는 바뀐 플랫폼의 검사만 돌고, 다른 때는 모두 돈다. 가르는 기준은 `.github/changed-platforms.sh` 에 있고, 루트에 파일이나 폴더를 더하면 거기에도 넣는다. 넣지 않으면 두 쪽이 다 돈다. 안드로이드의 작업에 단계를 더하면 다른 단계처럼 `if` 를 단다.

안드로이드는 `build`, `unit-test`, `lint`, `device-test (API 30)`, `device-test (API 36)` 이 따로 돌고, iOS 는 `ios` 하나다. 여섯이 모두 필수 검사다. 고치지 않은 쪽의 검사는, 안드로이드의 다섯은 단계를 건너뛰고 `ios` 는 조각을 건너뛰어 바로 통과한다. 실패하면 보고서가 실행 화면에 올라온다. 기기 테스트는 버전마다 `device-shard` 둘이 나눠 돌리고 `device-test` 는 그 결과를 모으기만 하므로, 실패한 까닭은 조각에서 본다([ADR 0009](docs/adr/0009-ci-runs-device-tests-on-the-oldest-and-newest-api.md)). iOS 도 `ios-shard` 둘이 나눠 돌리고 `ios` 는 결과를 모으기만 한다. 새 테스트는 저절로 한쪽에 들어간다([ADR 0029](docs/adr/0029-ios-check-runs-on-two-macs.md)). 흔들리는 테스트를 재시도로 가리지 않는다. iOS 만 시뮬레이터가 누름을 잃은 흔적이 시스템 기록에 있는 테스트를 한 번 다시 돌리고, 검사의 요약에 남긴다([ADR 0030](docs/adr/0030-ios-reruns-a-test-only-when-the-simulator-lost-a-touch.md)). `lint` 는 `ktlintCheck` 와 `detekt` 도 돌리고, 틀린 모양은 실행 기록에 바로 적힌다.

## 함정

- 디버그 앱은 StrictMode 의 VM 규칙을 어기면 죽는다. 닫지 않은 자원이나 새는 액티비티가 그렇다. 구글 지도와 광고, 결제의 코드에서 난 것만 넘긴다(`GalleryApplication`). 액티비티는 StrictMode 가 의심하면 바로 죽지 않고, 다음 창이 초점을 받고 메인 스레드의 줄이 빈 뒤에도 남아 있을 때 죽는다(`ClosedActivities`). 이유는 logcat 의 `StrictMode` 에 있다. 안드로이드 11 에서는 시스템이 스스로 새는 것이 있어 닫지 않은 자원을 보지 않는다.
- 단위 테스트는 `GalleryApplication` 대신 빈 `Application` 으로 돈다(`robolectric.properties`). Robolectric 의 시스템 컨텍스트가 위의 StrictMode 를 어겨 테스트 프로세스가 죽기 때문이다. Hilt 가 필요한 테스트는 `@Config(application = HiltTestApplication::class)` 를 단다.
- 단위 테스트의 안드로이드 버전은 `app/build.gradle.kts` 의 `robolectricAndroid` 에 있는 것뿐이다. `@Config(sdk)` 나 `targetSdk` 에 새 버전을 쓰거나 Robolectric 을 올리면 함께 고친다. 빠지면 `no artifacts found for` 로 실패한다.
- 단위 테스트는 디버그에서만 돈다. 릴리스에는 Compose 테스트용 액티비티가 없다.
- 화면 테스트의 규칙은 `screenRule()` 로 만든다. Compose 의 `createAndroidComposeRule()` 은 상태를 바꾼 작업 스레드에서 코루틴을 이어 가서, 때가 겹치면 화면도 거기서 그려 `CalledFromWrongThreadException` 으로 실패한다. `:konsist:test` 가 막는다.
- 판이나 대화 상자는 `captureScreenRoboImage` 로 찍지 않는다. 맥에서 두 창을 겹칠 때 빈 픽셀이 생겨 CI 와 어긋난다. `onNode(isDialog()).captureRoboImage(...)` 로 그 창만 찍는다.
- 화면을 찍기 전에 무엇을 누를 때는 `performClick` 대신 `performSemanticsAction(SemanticsActions.OnClick)` 을 쓴다. 손가락으로 누르면 맥에서 누른 곳에 빈 픽셀이 하나 남아 CI 와 어긋난다. 한 점만 바뀐 그림은 다시 찍어도 덮어쓰이지 않으니 지우고 찍는다.
- 대화 상자에 글 칸을 둘 때는 `TextFieldState` 를 받는 것을 쓴다. `value` 를 받는 옛 글 칸은 초점이 가면 Robolectric 에서 테스트가 끝나지 않는다.
- 전체 화면은 캡처를 막아 스크린샷이 검다. 에뮬레이터에서는 `adb shell settings put secure disable_secure_windows 1` 로 풀고 본다. 디버그 시스템에서만 듣는다.
- 새 의존성의 라이선스가 Apache 2.0 이 아니면 `licensee` 가 실패한다. `app/build.gradle.kts` 에서 허락하고, 라이선스 화면에 그 전문도 보인다. `licensee` 는 POM 만 보므로 다른 라이브러리를 이름만 바꿔 품은 것은 잡지 못한다. jar 의 패키지를 보고 `assets/licenses` 에 전문을 더한다.
- `enableEdgeToEdge` 는 액티비티의 `onCreate` 에서만 부른다. 화면 안에서 다시 부르면 그 화면을 연 채 접고 펼 때 액티비티가 새어 디버그 앱이 죽는다. `FoldTest` 가 막는다.
- `GalleryApp` 의 화면은 Navigation 의 `composable` 이 아니라 `screen` 으로 둔다. `composable` 로 두면 화면이 바뀌는 동안 떠나는 화면이 위에 남아, 닫히는 전체 화면의 휴지통이 눌린다. `:konsist:test` 가 막는다.
- 메뉴가 있는 화면은 전체 화면이 덮어도 버리지 않는다(`KeptUnder`, [ADR 0031](docs/adr/0031-screens-under-the-viewer-are-kept.md)). `LaunchedEffect` 와 `DisposableEffect` 가 전체 화면을 여닫아도 끝나지 않는다. 떠날 때 할 일이면 `LocalIsCovered` 를 열쇠에 넣는다.
- 전체 화면을 여닫을 때 커지고 작아지는 사진은 모든 화면 위에 그려진다. 전체 화면이나, 사진을 여는 화면의 위에 뜨는 것을 더하면 `abovePhoto` 를 붙인다. 빼면 사진에 덮였다가 움직임이 끝날 때 튀어나온다. 단추와 메뉴는 `ButtonsOverPhotoTest` 가 본다.
- 크기가 프레임마다 바뀌는 것을 `alpha` 나 `fadeIn` 으로 옅게 하지 않는다. 크기에 꼭 맞는 층이 프레임마다 새로 생겨 GPU 에 90MB 넘게 쌓인다. `sharedPhoto` 처럼 그린다.
- 사진을 읽는 함수는 도중에 멈출 수 없다. `readApart` 로 화면과 떨어져서 읽는다. 화면에 딸린 코루틴에서 바로 읽으면, 느린 기기에서 접고 펼 때 닫힌 액티비티를 붙잡아 디버그 앱이 죽는다.
- 유리의 세기는 디버그 앱과 함께 깔리는 「유리 다듬기」에서 실제 사진 위에 움직여 본다. 이 화면(`app/src/tuning`)은 디버그와 속도를 재는 앱에만 있다. 유리(`Glass`)는 `backdropSource` 를 붙인 그림의 바깥에 둔다. 안에 두면 스스로를 비춘다.
- 접고 펴는 것은 에뮬레이터에서 앱을 켠 채 `adb shell wm size 1248x1972` 와 `wm size reset` 으로 볼 수 있다. 폴더블 AVD 의 `adb emu fold` 만으로는 화면이 작아지지 않는 이미지가 있다.
- 찍은 곳의 권한(`ACCESS_MEDIA_LOCATION`)은 `placePermissions` 로 사진 권한과 함께 요청한다. 일부 허용에서 혼자 요청하면 안드로이드가 창 없이 거절한다. 위도와 경도는 로그, 예외의 글, 테스트 이름에 적지 않는다.
- 지도의 키는 `~/.config/zk-gallery/maps-api-key` 에 두면 빌드할 때 들어간다. 없으면 지도 화면이 안내를 보인다. 키가 든 매니페스트나 APK 를 올리거나 보여 주지 않는다. 키는 앱 이름과 서명으로 묶여 있어 이름이 다른 앱에서는 지도가 나오지 않을 수 있다. 폴드8 의 `benchmark` 앱에서는 열렸다.
- 구글 지도의 그림은 기기의 Play 서비스가 그려서, 오래된 Play 서비스에서는 다르게 움직인다. 안드로이드 15 와 16 의 구글 API 이미지가 옛 렌더러를 쓴다. 매니페스트의 `org.apache.http.legacy` 를 빼면 앱이 죽고, 여백(`setPadding`)은 다음에 카메라가 움직일 때 적용된다.
- 광고는 꺼져 있다. 릴리스는 `~/.config/zk-gallery/admob-ids` 가 있을 때만 진짜 광고를, 디버그와 `benchmark` 는 `-Pads=test` 를 줄 때만 시험 광고를 켠다(`BuildConfig.HAS_ADS`). 광고를 말하는 글은 끈 것과 켠 것(`_with_ads`)이 따로 있어 함께 고친다. `NoAdsTest` 는 꺼진 앱을 보므로 단위 테스트에는 `-Pads=test` 를 주지 않는다. 진짜 광고를 부르거나 누르지 않는다. 켠 앱을 구글 플레이가 없는 에뮬레이터에서 열면 사지 않은 것으로 보고 광고가 나온다. 산 앱을 보려면 디버그 앱의 `shared_prefs/ad-free.xml` 에 `owned` 를 참으로 적는다.
- 위에 광고를 두는 화면을 바꾸면 `GalleryApp` 의 `AdRoutes` 와 `BelowAd` 를 함께 고친다. 화면 테스트는 구글의 광고 대신 `FakeAd` 를, 결제 대신 `FakePlayStore` 를 쓴다.
- 광고 SDK 의 매니페스트는 권한을 더할 뿐 아니라 지우기도 한다(`RECEIVE_BOOT_COMPLETED`). 버전을 올리면 `check*Permissions` 의 「없는 것」도 본다.
- `:e2e` 는 앱의 프로세스 밖에서 `testTag` 로 요소를 찾는다. 따로 뜨는 창(대화 상자, 판) 안의 태그는 그 창에 `showTagsToOtherApps` 를 붙여야 보인다. 앱을 `pm clear` 로 지우고 시작하니 실제 기기에서 돌리지 않는다.
- 화면 테스트는 구글 지도 대신 `FakeMap` 을 쓴다. 구글 지도(`GoogleMapCanvas`)는 구글 API 이미지의 에뮬레이터에서 눈으로 본다.
- Room 스키마를 바꾸면 버전을 올리고 `app/schemas` 의 새 JSON 을 함께 커밋한다.
- AndroidX 의 새 버전은 더 높은 compileSdk 나 AGP 를 요구할 수 있다. 라이브러리를 더하거나 올리면 `assembleDebug` 로 먼저 확인한다.

## iOS

Xcode 26.6 과 iOS 26.5 시뮬레이터를 쓴다. 다른 도구는 깔지 않는다. 서명은 시뮬레이터용뿐이고 프로젝트에 개발 팀을 넣지 않는다.

```sh
ios/check-network.sh                                 # 인터넷을 쓰는 코드가 없는지 본다
xcrun swift-format lint --strict --recursive ios     # 고치기는 format --in-place --recursive ios
xcodebuild test -project ios/Gallery.xcodeproj -scheme Gallery \
  -destination 'platform=iOS Simulator,name=iPhone 17,OS=26.5' -derivedDataPath build/ios
ios/measure.sh                                       # 속도. 쓰는 법을 보인다. 자세한 것은 docs/specs/performance.md
```

- 폴더가 Xcode 와 맞춰져 있다(동기화 그룹). `ios/Gallery`, `ios/GalleryTests`, `ios/GalleryUITests` 에 파일을 넣으면 타깃에 들어가고 프로젝트 파일은 바뀌지 않는다. 공유 확장(`ios/GalleryShare`)과 그 테스트(`ios/GalleryShareTests`)도 같다.
- 확장이 `ios/Gallery` 의 파일을 쓰려면 프로젝트의 예외 목록(`membershipExceptions`)에 GalleryShare 와 GalleryShareTests 둘 다 적는다. 전체 화면의 그림, 색, 글이 그렇다. 적지 않으면 `cannot find ... in scope` 로 실패한다.
- 다른 앱에서 공유해 확장을 볼 때는 `simctl install` 로 새로 깐다. UI 테스트는 이 앱을 켤 때만 새로 깔아서, 사진 앱만 켜는 테스트에서는 옛 확장이 뜬다. 확장은 앱에 준 언어가 아니라 기기의 언어를 따른다.
- 글은 `Localizable.xcstrings` 에 안드로이드의 문자열 이름과 같은 뜻의 열쇠로 다섯 언어를 함께 넣고 `Text(.photos)` 처럼 쓴다. 홀로 선 날짜를 문자열로 만들 때는 `.dateTime` 대신 `.title` 로 써서 스페인어의 첫 글자를 크게 한다. `Text(date, format:)` 는 스스로 크게 쓴다. 한 언어라도 빠지면 `LocalizationTests` 가 실패한다.
- Swift 의 경고는 오류다.
- 색은 `Colors.xcassets` 의 역할(`.surface`)로, 글자는 `textRole(.titleMedium)` 으로 쓴다. `primary` 는 SwiftUI 의 이름과 겹쳐 `AccentColor` 에 있다.
- 가짜 사진은 `-fakePhotos 300` 처럼 장수로 넣는다. 날짜를 골라 넣으려면 `-fakePhotoDays 0,3,-40` 처럼 며칠 전인지 적는다. 하루에 두 장씩 들어가고 음수는 앞날이다. 가짜로 켜면 열 수 같은 앱의 설정을 비우고 시작한다. 남기려면 `-keepsSettings YES` 를 준다.
- 시뮬레이터를 오래 켜 두면 `simctl ui appearance dark` 를 앱이 따르지 않을 때가 있다. 기기를 다시 켠다.
- UI 테스트는 `-fakePhotoAccess full` 처럼 권한을 가짜로 넣고 켠다. 넣지 않으면 권한 화면에서 막힌다. 값은 `FakePhotoLibrary` 에 있고 디버그 빌드에서만 듣는다. 크게 열거나 공유하는 사진의 iCloud 원본은 `-fakeOriginals receiving`, 넘기는 도중에 다른 곳에서 지워지는 것은 `-fakeGoneWhenReading 293,294`(293 을 읽기 시작할 때 294 가 지워진다), 찍은 곳은 `-fakePlaces none|cities|everywhere|close`, 지도를 받지 못한 때는 `-fakeMapOffline YES`, 화면 녹화는 `-fakeCapture YES`, 앞에 갑자기 꺼진 일은 `-fakeCrash YES`, 앨범이 없는 것은 `-fakeAlbums none`, 담아 둔 태그는 `-fakeTags some|unreadable`, 메인 스레드가 거듭 멈추는 느린 기기는 `-fakeStall 0.1`, 손이 닿을 때마다 멈추는 것은 `-fakeHang 1.3` 으로 흉내 낸다.
- `UserFlowTests` 만 가짜 없이 기기의 사진을 쓴다. 사진 석 장과 앨범을 만들어 함께 쓰고, 모두 끝난 뒤에 한 번 지운다. 지우는 창이 뜨지 않으면 그 뒤에 사진을 바꾸는 일이 모두 멈추므로 테스트 사이에 지우지 않는다. 시스템의 창은 `SystemWindows` 로 누른다. 창이 떠야 끝나는 일은 메인 액터 밖에서(`Task.detached`) 시작한다. 창을 기다리는 동안 메인 액터가 비지 않아 `Task` 로는 시작되지 않는다.
- UI 테스트에서 기다릴 때는 `eventually`, `appears()`, `disappears()` 를 쓴다. CI 의 시뮬레이터는 몇십 초씩 멈춰서 시간으로 재는 `waitForExistence(timeout:)` 와 `wait(for:timeout:)` 는 앱이 맞아도 실패한다. 알림처럼 스스로 사라지는 것은 `-fakeStaysShown YES` 로 남겨 두고 본다. 바로 읽으므로 움직이는 도중일 수 있다. 자리를 재거나 돌아온 앱을 누르기 전에는 멈춘 것을 본다.
- 누른 것이 듣지 않아도 다음 누름이 되는 곳에서는 누른 뒤 바로 확인한다. 「고르기」 뒤에는 `0장 고름` 을 본다. 그래야 시뮬레이터가 누름을 잃은 것을 CI 가 가려낸다(ADR 0030).
- 접근성 검사는 `app.audit()` 으로 한다. 앱이 바쁘면 XCTest 가 가리키는 요소 없이 읽을 말이 없다고 하는데, 이것을 넘긴다. 20초 안에 끝나지 않아 XCTest 가 버린 검사는 세 번까지 한다.
- 앱이 0.1초만 멈춰도 `swipeUp()` 의 움직임이 하나로 뭉쳐 와서 격자가 넘어가지 않는다. 넘어가야만 다음 줄이 맞는 테스트는 `swipeUp(velocity: .slow)` 를 쓴다. 공유 확장의 첫 손짓은 더 늦게 올 때가 있고 XCUITest 도 확장을 기다리지 않는다. 확장에서는 손을 댄 채 기다렸다가 반 장 넘게 끈다(`turnThePage`).
- 달력을 넘긴 뒤에는 사진이 있는 날의 `isHittable` 이 눌리는데도 거짓이다. 앱 안에서 `accessibilityHitTest` 로 짚으면 맞게 잡힌다. 테스트에서는 그 자리(`coordinate`)를 눌러 확인한다.
- 지도의 핀은 접근성 트리에 두 번 나온다. UI 테스트에서는 지도 바로 아래의 것(`otherElements["지도"].children(matching: .button)`)으로 찾는다. `AnnotationContainer` 안의 것은 지도가 멈춘 뒤에도 빠져 있을 때가 있다. 바로 아래에는 화면 밖에 미리 놓인 핀도 있다. `pinch` 는 지도 전체가 아니라 핀에 한다. 지도에 하면 손가락이 유리 메뉴 위에서 시작해 듣지 않는다.
- 보던 자리는 `SeenPlacesFile` 이 앱 폴더에 적는다. `@SceneStorage` 는 되살릴 때 빈 채로 올 때가 많아 쓰지 않는다. 화면에 되살릴 것을 더하면 `SeenPlaces` 에 넣는다. 위도와 경도는 넣지 않는다. 테스트에서는 홈으로 보내고 앱이 자리를 담았다는 알림(`places-saved`)을 본 뒤 `terminate()` 하고 `-keepsSettings YES` 를 더해 켠다. 빼면 가짜 사진이 앱 폴더를 비워 자리도 지워진다.
- 뒤로 가기를 눌러도 `NavigationStack` 의 path 는 조금 뒤에 바뀐다. 그 사이의 누름을 막을 때는 path 가 아니라 `ClosingPage` 를 본다.
- 단추가 아닌 것의 누르기는 `onTapGesture` 가 아니라 `Tap` 으로 받는다. `onTapGesture` 는 누른 직후 앱이 1초 넘게 멈추면 누름을 버린다. `Button` 은 멈춰도 받지만, 격자에서는 길게 누르거나 오므린 손을 떼도 눌린다. 길게 누르기도 UIKit 의 것 대신 `LongPress` 를 쓴다. UIKit 의 것은 멈춘 사이에 뗀 짧은 누름을 길게 누른 것으로 받을 때가 있다.
- `GroupList` 밖에 `Toggle` 을 두면 `.gesture(SwitchTouch())` 를 붙인다. 시스템의 스위치는 누른 직후 앱이 0.1초만 멈춰도 누름을 버린다. `Button`, 메뉴, `NavigationLink` 는 0.1초와 0.3초를 멈춰도 받는다.
- 좁고 넓은 것은 `isWideWindow` 로 나눈다. 기기의 종류나 size class 로 나누지 않는다. 아이패드 시뮬레이터에서 창의 오른쪽 아래 모서리를 끌면 창의 크기가 바뀐다. 창의 크기를 바꾸는 테스트(`testShrinkingTheWindowWhileItBouncesLeavesNoGap` 과 `CalendarTests`, `GridTests` 의 `testDraggingTheCornerOfTheWindow...`, `testWideningTheWindowToFitEveryPhotoKeepsThePlace`)는 CI 의 아이폰에서 건너뛰므로, 달력이나 격자의 자리를 고치면 아이패드 시뮬레이터에서 돌린다.
- 멈추기를 기다리지 않고 튕기거나 끌 때는 `app.touch` 를 쓴다. 대자마자 움직이면 시뮬레이터가 거의 다 잃으니 0.05초 대고 있다가 움직인다.
- 유리 메뉴의 알약에 `.isTabBar` 를 주지 않는다. 자리마다 안의 아이콘과 글까지 단추로 바뀐다.
- CI 의 시뮬레이터는 `ios/simulator.sh` 가 고른다. 막 켜진 러너는 시뮬레이터를 1분 넘게 모를 때가 있어, 이름으로 바로 부르면 xcodebuild 가 1분 만에 기기가 없다고 끝난다. iOS 26.5 가 없으면 있는 26 가운데 가장 새것으로 돌리고 경고를 남긴다.
- `check-network.sh` 는 소스의 이름만 본다. 남의 라이브러리 안이나, `url.lines`, `CGImageSourceCreateWithURL`, `AVPlayer(url:)` 처럼 주소를 받는 다른 시스템 함수는 잡지 못한다.
