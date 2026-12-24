# AGENTS.md

기기 안의 사진만 보는 안드로이드 갤러리 앱이다. 인터넷 권한이 없는 것이 이 앱의 약속이다.

## 지킬 것

- 인터넷 권한과 네트워크 코드를 넣지 않는다. 의존성이 끌어와도 안 된다. `check*NoInternetPermission` 과 lint `BannedNetworkApi` 가 막는다.
- 화면의 글은 문자열 리소스로 두고 한국어(`values-ko`)와 영어(`values`)를 함께 넣는다.
- 화면은 휴대폰 크기와 펼친 폴드 크기에서 모두 본다.
- `feature/*` 는 `core`, `data/repository`, `data/model` 만 쓰고 서로 부르지 않는다. `:konsist:test` 가 막는다.
- 테스트는 JUnit 4 로 쓴다. 시험 사진은 테스트가 만들고 지운다.
- 커밋과 PR 제목은 `feat: `, `fix: `, `docs: `, `chore: ` 뒤에 한국어로 쓴다. 본문은 `- ` 불릿이다.
- 할 일은 zk-note 앱의 zk-gallery 프로젝트에 있다(`zk-gallery#번호`).

## 명령

JDK 17 이상이 있어야 하고, 전체 단위 테스트에는 21 이 있어야 한다. 시스템 Java 가 낮으면 Android Studio 의 것을 쓴다.

```sh
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

./gradlew check assembleDebug assembleRelease        # 기기 테스트를 뺀 모든 검사
./gradlew testDebugUnitTest --tests '*PhotoIndexer*' # 고른 단위 테스트
./gradlew recordRoborazziDebug                       # 화면 그림을 새로 찍는다
./gradlew verifyRoborazziDebug                       # 찍어 둔 그림과 견준다
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest
```

- 기기 테스트에는 `ANDROID_SERIAL` 을 꼭 준다. 없으면 연결된 모든 기기에서 돌고, 끝나면 그 기기의 앱과 앱 데이터를 지운다.
- 다른 일과 함께 돌릴 때는 `--max-workers=4 -Dorg.gradle.jvmargs=-Xmx3g` 로 낮춘다.

## CI

PR 과 main 에서 `build`, `unit-test`, `lint`, `device-test (API 30)`, `device-test (API 36)` 이 따로 돈다. 실패하면 보고서가 실행 화면에 올라온다. 흔들리는 테스트를 재시도로 가리지 않는다.

## 함정

- 디버그 앱은 `StrictMode.detectAll().penaltyDeath()` 로 돈다. 네트워크뿐 아니라 닫지 않은 자원이나 새는 액티비티에도 앱이 죽는다. 이유는 logcat 의 `StrictMode` 에 있다.
- 단위 테스트는 `GalleryApplication` 대신 빈 `Application` 으로 돈다(`robolectric.properties`). 위의 StrictMode 가 Robolectric 에서 테스트 프로세스를 죽이기 때문이다. Hilt 가 필요한 테스트는 `@Config(application = HiltTestApplication::class)` 를 단다.
- 단위 테스트는 디버그에서만 돈다. 릴리스에는 Compose 테스트용 액티비티가 없다.
- Room 스키마를 바꾸면 버전을 올리고 `app/schemas` 의 새 JSON 을 함께 커밋한다.
- 도구는 AGP 8.13, Gradle 8.13, Kotlin 2.1.21, compileSdk 36 에 맞춰져 있다. AndroidX 의 새 버전은 AGP 9 나 compileSdk 37 을 요구할 수 있으니 올리기 전에 확인한다.
