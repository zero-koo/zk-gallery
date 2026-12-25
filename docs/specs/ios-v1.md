# iOS v1 스펙

안드로이드의 [v1.md](v1.md) 를 기준으로 iOS 에서 다른 것만 적는다. 「같음」인 것은 v1.md 의 그 절을 따른다. 거기 적힌 안드로이드의 클래스 이름과 API 는 방법일 뿐 기준이 아니다. 모양은 [DESIGN.md](../../DESIGN.md), 용어는 [CONTEXT.md](../../CONTEXT.md) 에 있다. 할 일은 zk-note 의 zk-gallery#52 아래에 있다.

아직 코드는 없다. 안드로이드의 새 디자인(zk-gallery#28)이 끝난 뒤 시작하므로, 만들 때의 v1.md 와 DESIGN.md 를 따른다.

「SDK」는 Xcode 26.6 에 든 iOS 26.5 SDK 의 헤더에서 본 것이다. 개발자 포럼의 글은 사이트가 자동으로 읽는 것을 막아 검색에 나온 내용으로만 보았다. 앱을 돌려서 본 것은 아직 없고, 돌려 봐야 아는 것은 [아래](#아직-확인하지-못한-것)에 모았다.

## 오너가 정한 것

2026-12-26 에 정했다. 바꾸려면 오너에게 묻는다.

| 정한 것 | 적은 곳 |
|---|---|
| 이 레포의 `ios/` 에 두고 코드는 Swift 로 따로 쓴다. 설계, 디자인, 용어는 함께 쓴다 | [ADR 0025](../adr/0025-ios-lives-in-this-repo-without-shared-code.md) |
| iOS 26 부터이고 시뮬레이터로만 본다 | [테스트](#테스트) |
| 기능은 안드로이드와 똑같이 전부 넣는다 | 아래의 표. 「없음」은 iOS 가 막거나 필요가 없는 것뿐이다 |
| 구성은 같게, 유리와 움직임은 애플 것 | [메뉴와 테마](#메뉴와-테마-55) |
| 지도는 애플 지도다 | [지도](#지도-62) |
| 앨범과 즐겨찾기는 사진 앱과 함께 쓴다 | [ADR 0026](../adr/0026-ios-keeps-photos-albums-and-trash-in-the-photo-library.md) |
| 지운 사진은 「최근 삭제된 항목」으로 보내고 휴지통에는 되돌리는 방법을 안내한다 | [휴지통](#즐겨찾기와-휴지통-61-63) |
| 원본이 iCloud 에만 있으면 크게 열 때만 받는다 | [ADR 0027](../adr/0027-ios-uses-the-internet-for-the-map-and-opened-icloud-photos.md) |
| 다른 앱의 공유 메뉴에서 이 앱으로 사진을 연다 | [공유로 열기](#공유로-열기-64) |

## 한눈에

| v1.md 의 화면 | 무엇 | iOS |
|---|---|---|
| 메뉴와 테마 | 메뉴 넷과 따로 있는 더보기, 떠 있는 자리 | 같음 |
| | 유리를 그리는 법, 더보기가 펼쳐지는 움직임, 뒤로 가기 | 다름 |
| 권한 | 까닭을 먼저 보이는 권한 화면, 전체 허용, 일부 허용 | 같음 |
| | 거절한 뒤 다시 묻기, 고른 사진 바꾸기, 권한이 바뀐 것을 아는 법 | 다름 |
| 찍은 곳과 지도 | 켜고 끄기, 묶음, 핀, 고른 묶음의 판과 격자 | 같음 |
| | 찍은 곳을 읽는 법, 지도의 바탕, 인터넷이 없을 때를 아는 법 | 다름 |
| | 찍은 곳의 권한, 읽는 동안의 진행 | 없음 |
| 격자 | 날짜 띠, 열 수, 빠른 넘기기, 보던 자리, 별 | 같음 |
| | 찍은 때가 없는 사진의 날, 썸네일을 만드는 법 | 다름 |
| | 「날짜 모름」, 첫 색인의 알림줄, 디스크의 썸네일 캐시 | 없음 |
| 전체 화면 | 넘기기, 확대, 쓸어 닫기, 공유, 즐겨찾기, 앨범에 넣기 | 같음 |
| | 원본 받기, 지우기, 정보, 화면을 가리는 법 | 다름 |
| 고르기 | 끌어서 고르기, 할 일의 단추, 남는 것 | 같음 |
| | 끝내는 법, 지울 때의 확인 | 다름 |
| 달력 | 달력, 그날의 격자, 빠른 넘기기 | 같음 |
| | 읽는 곳(색인이 아니라 목록) | 다름 |
| | 「날짜 모름」 | 없음 |
| 앨범 | 띠, 만들기, 이름 바꾸기, 지우기, 넣고 빼기, 표지 고르기 | 같음 |
| | 내 앨범과 기기 앨범을 나누는 기준, 놓는 순서 | 다름 |
| 즐겨찾기 | 별을 준 사진의 격자 | 같음. 별은 사진 앱의 것이다 |
| 휴지통 | 되돌리기, 완전히 지우기, 비우기, 지워질 날 | 없음. 안내로 바꾼다 |
| 설정과 앱 정보 | 테마, 열 수, 지도, 오류 기록, 버전, 개인정보, 라이선스 | 같음 |
| | 오류 기록을 모으는 법, 볼 수 없는 사진의 안내 | 다름 |
| | 색인 다시 만들기 | 없음 |
| 폴드와 큰 화면 | 넓은 화면의 배치, 보던 자리 | 같음. 아이패드에서 쓴다 |
| 빈 화면 | v1.md 의 표 | 같음. 카메라 열기, 휴지통, 「날짜 모름」만 뺀다 |
| 화면 낭독기 | 읽는 글 | 같음. VoiceOver 다 |
| (안드로이드에 없음) | [공유로 열기](#공유로-열기-64) | iOS 에만 있음 |

## 화면

### 메뉴와 테마 (#55)

- 왼쪽 아래의 알약에 사진, 달력, 지도, 앨범이 있고 오른쪽 아래에 둥근 더보기 단추가 따로 있다. 아이패드에서도 같은 자리다.
- **시스템의 탭 막대(`TabView`)로는 만들지 않는다.** 혼자 떨어지는 자리는 검색(`TabRole.search`)뿐이고 SDK 에 다른 역할이 없다. 더보기에 검색 역할을 주면 낭독기와 시스템이 검색으로 안다. 아이패드에서는 탭 막대가 위로 간다([문서](https://developer.apple.com/documentation/swiftui/tabviewstyle/sidebaradaptable)).
- 대신 시스템 유리로 직접 놓는다. 알약은 `glassEffect(.regular.interactive(), in: .capsule)`, 더보기는 `.buttonStyle(.glass)` 를 준 `Menu`, 둘은 `GlassEffectContainer` 하나에 둔다. 이 모양의 코드가 SDK 에서 타입 검사를 통과하는 것까지 보았다.
- 더보기는 시스템 메뉴로 펼쳐진다. 즐겨찾기에는 장수를 적고 휴지통에는 적지 않는다. 장수를 알 수 없다.
- 유리는 시스템이 그린다. 안드로이드의 세기(`GlassStyle`)와 단계(`GlassTier`)를 옮기지 않는다. 투명도 줄이기와 움직임 줄이기, 유리의 모양을 고르는 설정에 시스템이 맞추고, 직접 만든 부품은 그 설정에서 다시 보라고 애플이 적었다([문서](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)). 아주 밝은 사진과 어두운 사진 위에서 글이 읽히는지 그림으로 본다. 유리 위에 유리를 겹치지 않는 것은 같다.
- 직접 만든 알약의 자리마다 VoiceOver 의 고른 상태(`.isSelected`)와 이름을 준다. `TabView` 가 해 주던 일이다.
- 아이콘은 Material Symbols 대신 SF Symbols 를 쓴다. 색의 값과 역할, 날짜 숫자의 글꼴(Barlow Semi Condensed)은 DESIGN.md 와 같다. 글은 시스템 글꼴이고 Dynamic Type 을 따른다.
- 뒤로 가기는 시스템의 뒤로 단추와 화면 끝에서 쓸기다. 달력, 지도, 앨범에서 뒤로 가면 사진으로 간다는 규칙과 사진에서 뒤로 가면 앱을 나간다는 규칙은 iOS 에 없다. 고른 자리를 다시 누르면 그 자리의 첫 화면으로 가는 것은 같다.
- 고른 테마는 앱의 화면 모두에 적용한다. 앱이 뜨기 전의 시작 화면은 시스템이 기기의 테마로 그린다.

### 권한 (#56)

상태는 `authorizationStatus(for: .readWrite)` 로 본다. 옛 `authorizationStatus()` 는 일부 허용을 전체 허용이라고 답한다(SDK).

| 상태 | 화면 |
|---|---|
| 아직 묻지 않음 `notDetermined` | 권한 화면, 「허용」 |
| 전체 허용 `authorized` | 격자 |
| 일부 허용 `limited` | 격자와 「고른 사진 N장 · 바꾸기」 |
| 일부 허용, 고른 사진 없음 | 빈 화면과 「사진 고르기」 |
| 거절 `denied` | 권한 화면, 「설정 열기」 |
| 막혀 있음 `restricted` | 권한 화면. 스크린 타임이나 관리되는 기기에서는 바꿀 수 없다고 알리고 단추를 두지 않는다 |

- 한 번 답하면 iOS 는 다시 묻지 않는다([문서](https://developer.apple.com/documentation/photokit/delivering-an-enhanced-privacy-experience-in-your-photos-app)). 그래서 두 번 거절이 없고 한 번 거절하면 바로 「설정 열기」다.
- 권한은 `.readWrite` 하나만 요청한다. 묻는 창에 보이는 까닭(`NSPhotoLibraryUsageDescription`)도 한국어와 영어로 쓴다.
- 「바꾸기」와 「사진 고르기」는 `presentLimitedLibraryPicker` 를 연다. 앱을 켤 때마다 iOS 가 스스로 묻는 창은 `PHPhotoLibraryPreventAutomaticLimitedAccessAlert` 로 끈다.
- 고른 사진이 바뀌면 `PHPhotoLibraryChangeObserver` 로 안다(SDK). 권한은 앞으로 올 때마다 다시 보고 저장하지 않는다. 사진을 볼 수 없게 되면 메모리의 목록과 그림을 비운다.
- 설정에서 권한을 바꾸면 iOS 가 앱을 끝낸다는 답이 [개발자 포럼](https://developer.apple.com/forums/thread/64740)에 있다. 끝나도 남아도 위의 표대로 보여야 한다.
- 일부 허용에서는 이 앱이 만든 앨범만 읽고 고친다([WWDC21](https://developer.apple.com/videos/play/wwdc2021/10046/)). 공유 앨범은 보이지 않는다([WWDC20](https://developer.apple.com/videos/play/wwdc2020/10641/)). 앞의 문서는 앨범을 만들 수도 없다고 적지만 iOS 14 때의 글이다. 앨범 화면에는 사진 앱의 앨범을 모두 보려면 전체 허용이 필요하다고 한 줄 적는다.
- 고른 사진의 별을 읽을 수 있다는 것은 WWDC20 에서 보여 주었다. 고칠 수 있는지는 적힌 곳을 찾지 못했다. 사진마다 `canPerformEditOperation(.properties)` 로 보고, 안 되면 별 단추를 끈다. 물어보지 않고 고치면 예외로 앱이 죽는다(SDK).

### 격자 (#57)

- 사진만 읽는다. 동영상은 넣지 않고, Live Photo 는 멈춘 사진으로, 연속 촬영은 대표 한 장으로 보인다. 사진 앱에서 가린 사진은 기본 질의에 나오지 않는다(SDK 의 `includeHiddenAssets`). 컴퓨터에서 옮겨 온 사진도 기본 질의에 빠지므로 `includeAssetSourceTypes` 에 넣어 함께 읽는다.
- 사진마다 id(`localIdentifier`), 날을 정하는 때, 별, 찍은 곳만 담은 얇은 목록을 화면 스레드 밖에서 한 번에 만든다. 찍은 곳은 지도를 켰을 때만 담는다. 격자, 달력, 지도, 즐겨찾기가 이 목록을 나눠 쓴다. 색인은 없다([ADR 0026](../adr/0026-ios-keeps-photos-albums-and-trash-in-the-photo-library.md)).
- **찍은 때(`creationDate`)가 없으면 고친 때가 아니라 라이브러리에 더한 때(`addedDate`)를 쓴다.** iOS 의 `modificationDate` 는 속성이 바뀌어도 바뀐다(SDK). 별만 눌러도 사진이 오늘로 옮겨 갈 수 있다. `addedDate` 는 iOS 26 부터 늘 있으므로 「날짜 모름」이 없다.
- 줄은 앱이 세운다. `addedDate` 는 질의의 정렬에 쓸 수 있는 열쇠가 아니다([문서](https://developer.apple.com/documentation/photos/phfetchoptions)).
- 썸네일은 `PHCachingImageManager` 에 맡긴다. 디스크에 따로 담지 않는다. 인터넷은 허락하지 않고(`isNetworkAccessAllowed = false`, 기본값), 여러 번 나눠 주는 방식(`.opportunistic`)으로 받는다. 원본이 iCloud 에만 있으면 먼저 온 흐린 그림을 그대로 둔다. 한 번만 주는 방식은 이때 그림이 없을 수 있다. 아무것도 없으면 빈 칸(`surfaceContainer`)이다. iCloud 표시는 붙이지 않는다.
- 다른 곳에서 바뀐 것은 `PHPhotoLibraryChangeObserver` 로 받아 목록을 다시 만든다. 보던 자리를 지키는 규칙은 같다.
- 사진이 없을 때 「카메라 열기」를 두지 않는다. 카메라 앱을 여는 공개된 방법을 찾지 못했다.

### 전체 화면 (#58)

- 격자의 칸에서 커지고 제자리로 돌아가는 움직임은 시스템의 확대 전환(`navigationTransition(.zoom)`)을 쓴다.
- **보고 있는 사진 한 장만 iCloud 에서 받는다.** 양옆은 기기에 있는 것만 읽는다.
  - 화면 크기로 먼저 청하고, 두 배 넘게 키우면 원본을 청한다. 둘 다 기기에 있으면 받지 않는다.
  - 받는 동안에는 있는 그림 위에 진행을 보인다(`progressHandler`). 넘기거나 닫으면 그만둔다.
  - 받지 못하면 있는 그림을 두고 「원본을 받지 못했어요」와 「다시 시도」를 준다. 넘기기와 닫기는 계속 된다. 되풀이해 스스로 다시 받지 않는다.
- 지금 장은 화면 크기로, 양옆은 더 작게 두고, 원본은 보이는 곳만 푸는 원칙은 같다.
- 정보에는 날짜, 파일 이름, 크기, 든 앨범을 적는다. 가로와 세로는 늘 적는다. 파일의 용량은 공개된 속성이 없어(SDK 의 `PHAssetResource`) 원본이 기기에 있을 때만 읽어서 적는다. 앨범은 그 사진이 든 내 앨범이고 여럿일 수 있다.
- 공유는 원본을 임시 폴더에 꺼내 시스템의 공유 판에 넘기고, 판이 닫히면 지운다. 사진 앱에서 편집한 사진은 편집한 것을 보낸다. EXIF 는 지우지 않는다. iCloud 에만 있으면 이미 크게 연 사진이므로 받아서 보낸다.
- 지우면 iOS 의 확인 창이 뜬다. 앱은 따로 묻지 않는다. 취소하면(`PHPhotosError.userCancelled`) 알리고 그 사진에 머문다. 지운 뒤에 다음 사진이 나오는 규칙은 같다.
- 지우거나 고칠 수 없는 사진(컴퓨터에서 옮겨 온 것이나 공유 앨범의 것)이 있다. `canPerformEditOperation` 으로 보고 단추를 끈다.
- **화면을 녹화하거나 화면 공유, AirPlay 를 하는 동안 사진을 가린다.** SwiftUI 의 `isSceneCaptured` 가 이때 참이 된다([문서](https://developer.apple.com/documentation/swiftui/environmentvalues/isscenecaptured)). 검정 위에 「화면을 녹화하거나 공유하는 동안에는 사진을 가려요」를 두고 뒤로 가기는 된다. 끝나면 바로 다시 보인다.
- 스크린샷은 막지 못한다. 공개된 방법이 없다. 비밀번호 칸을 빌려 가리는 방법은 쓰지 않는다. 개인정보 안내에 그대로 적는다.
- 앱을 전환하는 화면에 남는 그림에도 사진이 보이지 않게, 뒤로 갈 때 가린다. 뒤로 간 다음 iOS 가 화면을 찍는다([문서](https://developer.apple.com/documentation/uikit/preparing-your-ui-to-run-in-the-background)). 확인 창이 뜰 때는 뒤로 간 것이 아니므로 가리지 않는다.

### 고르기 (#59)

- 안드로이드의 뒤로 가기 대신 위쪽 막대의 닫기로 끝낸다. 고르는 동안에는 화면 끝에서 쓸어 뒤로 가지 않는다.
- 지우기는 고른 것을 `performChanges` 한 번에 담는다. 확인 창이 한 번만 뜬다([문서](https://developer.apple.com/documentation/photos/phphotolibrary/performchanges(_:completionhandler:))). 안드로이드처럼 2,000장씩 나누지 않는다. SDK 에 적힌 한도가 없다. 취소하면 고른 것이 모두 남는다.
- 지울 수 없는 사진은 미리 빼고, 몇 장이 빠졌는지 알린다. 남는 것이 없으면 iOS 에 묻지 않는다.
- iOS 26 에서 지운 뒤 답이 오지 않는다는 [포럼의 글](https://developer.apple.com/forums/thread/806349)이 있다. 답을 기다리며 화면을 막지 않는다. 사진이 없어졌다는 알림이 먼저 오면 그것으로 끝난 것으로 본다.
- 공유할 때 원본이 기기에 없는 사진은 빼고, 「N장은 iCloud 에만 있어 빠졌어요. 크게 열면 받을 수 있어요」라고 알린다. 크게 열 때만 받기로 했기 때문이다. 한 번에 500장까지인 것은 같다.

### 달력 (#60)

- 색인이 아니라 격자와 같은 목록에서 날을 나눈다. 그래서 칸의 장수와 그날의 격자가 늘 같다. 보이는 달만 읽는 규칙은 필요 없다.
- 날은 기기의 시간대로 나누고, 시간대나 날짜가 바뀌면 다시 나눈다. 사진 앱은 찍은 곳의 시간대로 보일 수 있어 여행 사진의 날이 다를 수 있다. 안드로이드와 같게 두는 쪽을 골랐다.

### 앨범 (#61)

| 이름 | iOS 에서 무엇인가 | 관리하는 단추 |
|---|---|---|
| 내 앨범 | 사용자가 만든 앨범(`albumRegular`). 어느 앱에서 만들었든 같다 | 앨범마다 `canPerformEditOperation` 이 되는 것만 |
| 기기 앨범 | 사진 앱이 스스로 모으는 것(셀피, 스크린샷, 파노라마, 인물 사진, Live Photo, 애니메이션, 연속 촬영, RAW, 장노출, 공간 사진)과 공유 앨범, 가져온 사진, 컴퓨터에서 옮겨 온 앨범 | 없음 |

- 즐겨찾기, 모든 사진, 최근 항목, 가려진 항목, 동영상 앨범은 놓지 않는다. 앞의 셋은 다른 화면에 있다. 사진이 한 장도 없는 기기 앨범도 놓지 않는다.
- 공유 앨범의 사진은 기본 질의에 들지 않는다(SDK). 그 앨범에서만 보이고 격자, 달력, 지도에는 나오지 않는다.
- 내 앨범은 사진 앱에 놓인 순서대로다. 언제 만들었는지 알 수 없어 「나중에 만든 것부터」를 쓸 수 없다. 폴더 안의 앨범도 꺼내어 한 줄로 놓는다. 기기 앨범은 사진이 많은 것부터다.
- 장수는 질의를 해서 센다. `estimatedAssetCount` 는 어림값이고 없을 수도 있다(SDK).
- 만들고, 이름을 바꾸고, 지우고, 사진을 넣고 빼면 사진 앱에 바로 보인다. 사진 앱에서 바꾼 것은 격자와 같은 알림으로 온다.
- **표지는 고를 수 있지만 이 앱에만 보인다.** 사진 앱의 표지를 바꾸는 API 가 없다. 고른 표지는 앨범과 사진의 id 로 앱에 담고, 앨범이나 사진이 없어지면 자동 표지로 돌아간다.
- 앨범을 지울 때와 뺄 때 사진은 남는다고 알리고 묻는 것은 같다. iOS 도 따로 물으면 앱의 것은 뺀다.

### 지도 (#62)

- 찍은 곳은 사진 권한만으로 `PHAsset.location` 에서 읽는다. 파일을 열지 않고, 따로 담지 않는다. 그래서 읽는 진행도, 끌 때 지울 표도 없다. 위도와 경도가 모두 0 이면 없는 것으로 본다. 기기의 지금 위치는 묻지 않는다.
- **켜고 끄는 단추와 까닭은 그대로 둔다.** 지도를 열면 애플이 어느 지역을 보는지 알 수 있기 때문이다. 「시작」을 누르기 전에는 찍은 곳을 읽지도, 지도를 만들지도 않는다. 끄면 메모리의 것을 버린다. 설정에도 같은 단추가 있다.
- 묶는 규칙은 같다([ADR 0024](../adr/0024-only-the-map-uses-the-internet.md#묶음은-미리-만들어-둔다)). MapKit 의 자동 묶기를 쓰지 않는다. 고른 묶음을 따라가고 판과 격자가 같은 묶음을 보여야 한다. 80dp 는 80pt 로 읽는다.
- 지도의 바탕은 애플 지도의 라이트와 다크다. 안드로이드의 스타일 파일을 옮기지 않는다. 애플의 로고와 법적 표시가 메뉴와 판에 가리지 않게 여백을 준다.
- 유리는 지도 위에서도 시스템 유리다. 안드로이드는 지도를 담을 수 없어 불투명한 판을 쓰지만 iOS 는 시스템이 비춘다.
- 인터넷이 없을 때는 `mapViewDidFailLoadingMap` 으로 안다. 이 알림은 요청이 겹쳐도 올 수 있어([문서](https://developer.apple.com/documentation/mapkit/mkmapviewdelegate/mapviewdidfailloadingmap(_:witherror:))) 바로 알리지 않는다. 6초 안에 지도가 그려지지 않으면 알린다. 이 알림을 받으려고 SwiftUI 의 `Map` 대신 `MKMapView` 를 감싼다. 핀은 앱이 그리므로 지도가 비어도 보인다.
- 「구글 지도에서 열기」는 「애플 지도에서 열기」다. 누를 때 그 한 곳의 좌표를 지도 앱에 넘긴다.
- 키와 구글 플레이 서비스의 안내는 없다.

### 즐겨찾기와 휴지통 (#61, #63)

- 즐겨찾기는 사진 앱의 즐겨찾기를 읽고 고친다. 별을 풀거나 여러 장에 주는 규칙은 같다. 사진 앱에는 하트로 보인다.
- 휴지통은 안내 화면이다. 지운 사진은 읽을 수도 되돌릴 수도 없다([ADR 0026](../adr/0026-ios-keeps-photos-albums-and-trash-in-the-photo-library.md#휴지통은-읽을-수-없다)). 애플의 [도움말](https://support.apple.com/ko-kr/124460)대로 적는다.
  1. 사진 앱을 열고 위로 쓸어올린다.
  2. 「기타」에서 「최근 삭제된 항목」을 누른다.
  3. 「앨범 보기」를 누르고 Face ID 나 Touch ID 로 연다.
  4. 사진을 누르고 「복구」를 누른다. 여러 장이면 「선택」으로 고른다.
- 「30일쯤 뒤에 완전히 지워진다」고 적되 약속하지 않는다. iCloud 저장 공간이 넘치면 바로 지워질 수 있다([애플](https://support.apple.com/ko-kr/108922)). iCloud 사진을 켰으면 다른 기기에서도 지워진다는 말도 적는다.
- 사진 앱을 여는 단추는 두지 않는다. 공개된 주소를 찾지 못했다.

### 설정과 앱 정보 (#63)

- 테마, 열 수, 지도, 오류 기록이 있다. 색인이 없으니 색인 다시 만들기도 없다.
- 숨김 폴더의 안내 자리에는 「사진 앱에서 가린 사진은 여기에 나오지 않아요」를 적는다.
- 설정과 고른 표지, 오류 기록은 앱의 폴더 하나에 담고 백업에서 뺀다(`isExcludedFromBackup`). 안드로이드도 백업에서 뺀다. 애플은 이 표시가 [보장이 아니라 안내](https://developer.apple.com/documentation/foundation/optimizing-your-app-s-data-for-icloud-backup)라고 적으므로 개인정보 안내에서 「절대」라고 약속하지 않는다. `UserDefaults` 의 파일은 시스템이 관리해 이 표시를 붙여 둘 수 없으므로 쓰지 않는다. 사진의 id 는 기기마다 달라([WWDC21](https://developer.apple.com/videos/play/wwdc2021/10046/)) 옮겨도 쓸모가 없다.
- **오류 기록은 시스템의 MetricKit 이 준 것을 옮겨 적는다.** 켰을 때만 받고 끄면 지운다. 앱이 꺼진 뒤 다시 켤 때 온다([문서](https://developer.apple.com/documentation/metrickit)). Swift 의 오류는 안드로이드처럼 앱 안에서 안전하게 잡을 수 없다.
- 옮기는 것은 예외의 종류와 신호의 번호, 스택의 자리(모듈 이름과 주소), 앱과 iOS 의 버전, 기기 모델이다. 글로 된 까닭(`exceptionReason`, `terminationReason`, `virtualMemoryRegionInfo`)은 이름이나 경로가 들 수 있어 옮기지 않는다. 사진의 id 도 적지 않는다.
- 라이선스에는 Barlow(OFL 1.1)만 있다. 라이브러리를 더하면 함께 적는다.
- 개인정보 안내는 [ADR 0027](../adr/0027-ios-uses-the-internet-for-the-map-and-opened-icloud-photos.md) 의 표대로 iOS 의 것을 따로 쓴다.

### 공유로 열기 (#64)

다른 앱의 공유 메뉴에서 이 앱을 고르면 받은 사진을 바로 보인다. 안드로이드 v1 에는 없다.

- **공유 확장이 전체 화면을 직접 그린다. 앱을 열지 않는다.** 공유 확장이 앱을 여는 공개된 방법이 없다. `NSExtensionContext.open` 은 iOS 에서 오늘 보기와 iMessage 확장만 지원한다([문서](https://developer.apple.com/documentation/foundation/nsextensioncontext/open(_:completionhandler:))).
- 그래서 앱과 파일을 나눌 폴더(App Group)가 필요 없다. 무료 계정에서도 App Group 을 쓸 수 있다고 [애플의 표](https://developer.apple.com/help/account/reference/supported-capabilities-ios)에 있지만, 쓰면 받은 사진의 사본이 남을 자리가 생긴다.
- 사진만 받는다. 넘기기, 확대, 닫기만 있다. 즐겨찾기, 앨범, 지우기, 정보는 없다. 라이브러리의 사진이 아니고, 사진 권한도 묻지 않는다.
- 저장하지 않는다. 시스템이 준 임시 파일은 다 읽으면 시스템이 지운다([문서](https://developer.apple.com/documentation/foundation/nsitemprovider/loadfilerepresentation(fortypeidentifier:completionhandler:))). 닫으면 확장이 끝난다.
- 확장이 쓸 수 있는 메모리는 앱보다 훨씬 적다([애플](https://developer.apple.com/library/archive/documentation/General/Conceptual/ExtensibilityPG/ExtensionCreation.html)). 한 번에 한 장만 풀고, 화면 크기로 줄여 읽는다.
- 화면을 녹화하는 동안 가리는 것은 여기에도 같다.
- 공유 판 위에 뜨는 모양과 크기는 부른 앱과 iOS 가 정한다.

### 아이패드와 넓은 화면 (#65)

- 좁은 화면과 넓은 화면은 창의 너비 600pt 로 나눈다. 넓으면 펼친 폴드의 배치를 쓴다. 기기의 종류로 나누지 않는다. 아이패드에서는 창의 크기를 이어서 바꿀 수 있다([문서](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)).
- 창의 크기를 바꾸거나 돌려도 보던 자리, 고른 것, 확대한 곳, 열린 판이 남는다. 앱이 끝났다 되살아날 때도 같다.
- 창은 하나만 연다.
- 공유 판은 아이패드에서 누른 단추에 붙여 띄운다.

## 코드의 모양

- SwiftUI 로 그린다. 앱 하나와 공유 확장 하나이고, 둘이 함께 쓰는 전체 화면의 그림만 나눠 갖는다.
- 화면은 PhotoKit 을 바로 부르지 않고 사진 라이브러리를 감싼 한 곳만 본다. 시험에서는 그 자리에 가짜를 넣는다. 화면끼리 서로 부르지 않는 규칙은 같다.
- 권한으로 화면을 정하는 셈, 날짜 나누기, 지도의 묶음은 화면 없이 시험할 수 있는 함수로 둔다.
- 모양 검사는 Xcode 에 든 `swift-format` 을 쓰면 라이브러리를 더하지 않는다.

## 안드로이드의 ADR 가운데 맞는 것

| ADR | iOS | 까닭 |
|---|---|---|
| [0001](../adr/0001-mediastore-is-the-source-and-room-holds-a-slim-index.md) 원본과 색인 | 아님 | [0026](../adr/0026-ios-keeps-photos-albums-and-trash-in-the-photo-library.md) 이 대신한다. 사진을 복사하지 않는 것은 같다 |
| [0002](../adr/0002-no-network-is-enforced-by-the-build.md) 약속을 빌드가 지킨다 | 일부 | 검사로 막는다는 생각은 같고, 막는 방법과 약속은 [0027](../adr/0027-ios-uses-the-internet-for-the-map-and-opened-icloud-photos.md) 이다 |
| [0003](../adr/0003-one-gradle-module-with-tested-package-boundaries.md) 모듈 하나와 경계 | 일부 | 화면끼리 부르지 않는 것은 같다. Gradle 과 Konsist 는 없다 |
| [0004](../adr/0004-sync-walks-mediastore-outside-the-transaction.md) 맞추기 | 아님 | 색인이 없다 |
| [0005](../adr/0005-location-is-left-out-of-v1.md) 위치를 읽지 않는다 | 아님 | 0022 가 바꿨다. 공유할 때 EXIF 를 지우지 않는 것은 같다 |
| [0006](../adr/0006-partial-access-is-changed-by-requesting-again.md) 고른 사진 바꾸기 | 아님 | iOS 에는 고르는 화면을 여는 API 가 있다 |
| [0007](../adr/0007-viewer-blocks-screen-capture.md) 캡처를 막는다 | 일부 | 녹화와 화면 공유만 가린다. 스크린샷은 막지 못한다 |
| [0008](../adr/0008-database-encryption-waits-for-location.md) 암호화 | 아님 | 데이터베이스가 없다 |
| [0009](../adr/0009-ci-runs-device-tests-on-the-oldest-and-newest-api.md) CI 의 기기 테스트 | 아님 | iOS 의 검사는 zk-gallery#54 에서 정한다 |
| [0010](../adr/0010-junit4-and-roborazzi.md) JUnit 4 와 Roborazzi | 아님 | 도구가 안드로이드의 것이다 |
| [0011](../adr/0011-only-photos-proven-deleted-leave-user-records.md) 없는 사진 | 아님 | 앨범과 즐겨찾기의 기록이 앱에 없다 |
| [0012](../adr/0012-days-are-split-in-the-device-time-zone-outside-sql.md) 기기의 시간대 | 일부 | 시간대는 같다. 찍은 때가 없으면 고친 때 대신 더한 때를 쓴다 |
| [0013](../adr/0013-the-grid-reads-every-photo-as-a-slim-list.md) 얇은 목록 | 맞음 | 즐겨찾기와 찍은 곳도 이 목록에 담는다 |
| [0014](../adr/0014-the-photos-of-a-day-come-from-the-index.md) 그날의 사진 | 아님 | 색인이 없다. 달력과 그날의 격자가 같은 곳에서 읽는 것은 같다 |
| [0015](../adr/0015-the-calendar-gives-each-month-its-own-state.md) 달마다 상태 | 아님 | 달마다 따로 읽지 않는다 |
| [0016](../adr/0016-selection-has-its-own-view-model.md) 고르기를 따로 | 맞음 | 격자가 여럿인 것이 같다 |
| [0017](../adr/0017-albums-are-counted-from-the-visible-photos.md) 보이는 사진으로 센다 | 일부 | 앨범마다 질의해서 센다. 장수와 격자가 같아야 하는 것은 같다 |
| [0018](../adr/0018-hidden-folders-cannot-be-shown.md) 숨김 폴더 | 아님 | iOS 의 사진에는 폴더가 없다. 가린 사진의 안내가 그 자리에 온다 |
| [0019](../adr/0019-the-system-holds-the-chosen-theme.md) 고른 테마 | 아님 | 안드로이드의 시스템에 맡기는 방법이다 |
| [0020](../adr/0020-glass-is-drawn-from-one-recording-of-the-backdrop.md) 유리 | 아님 | 시스템 유리를 쓴다. 유리 위에 유리를 겹치지 않는 것은 같다 |
| [0021](../adr/0021-the-grid-and-the-viewer-share-one-list.md) 목록을 나눠 쓴다 | 맞음 | 달력과 지도까지 나눠 쓴다 |
| [0022](../adr/0022-places-are-read-only-while-turned-on.md) 찍은 곳은 켠 동안만 | 일부 | 켜고 끄는 것은 같다. 담지 않고, 권한과 뒤의 일이 없다 |
| [0023](../adr/0023-thumbnails-on-disk-have-no-list-file.md) 디스크의 썸네일 | 아님 | 시스템이 맡는다 |
| [0024](../adr/0024-only-the-map-uses-the-internet.md) 인터넷은 지도만 | 일부 | [0027](../adr/0027-ios-uses-the-internet-for-the-map-and-opened-icloud-photos.md) 이 대신한다. 묶음을 미리 만드는 것은 같다 |

## 성능 (#66)

- 재는 것은 v1.md 의 G1~G4, G8 과 얇은 목록을 만드는 시간이다. 색인과 APK 에 관한 G5~G7, G9, G10 은 없다.
- 사진 2만 장을 넣은 시뮬레이터에서 잰다. 맥의 성능으로 도는 값이라 v1.md 의 기준에 견주지 않는다. 값과 방법을 적고, 다음에 느려졌는지 보는 데 쓴다.

## 테스트

- 권한과 라이브러리는 가짜로, 실제 PhotoKit 은 시뮬레이터에서 본다. 사진은 `simctl addmedia` 로 넣고 테스트가 만든 것만 지운다.
- `simctl privacy` 는 사진의 전체 허용과 거절만 준다. 일부 허용은 가짜로 시험하고, 실제 고르는 화면은 손으로 본다.
- 녹화 중의 화면은 `isSceneCaptured` 를 참으로 넣어 시험한다. SDK 에서 넣을 수 있는 값이다.
- 오류 기록은 MetricKit 이 주는 것과 같은 모양의 JSON 을 넣어, 옮긴 글에 이름과 경로가 없는지 본다.
- 화면마다 라이트와 다크, 한국어와 영어, 큰 글자를 본다.

## 아직 확인하지 못한 것

**시뮬레이터에서 볼 것.** 맡은 티켓에서 확인하고 이 문서를 고친다.

| 무엇 | 티켓 |
|---|---|
| 일부 허용에서 별을 고칠 수 있는지. 앨범을 만들 수 있는지 | #56, #61 |
| 별을 주거나 앨범에 넣을 때도 iOS 가 묻는지. 문서에는 모든 변경에 묻는다고 적혀 있다 | #58, #61 |
| 앨범을 지울 때 iOS 가 따로 묻는지 | #61 |
| 2만 장의 목록을 만드는 시간. 찍은 곳까지 담을 때의 차이 | #57, #62 |
| 유리 메뉴가 사진과 지도 위에서 읽히는지 | #55, #62 |
| 공유 확장이 뜨는 모양과 메모리 | #64 |
| 휴지통의 안내가 iOS 26 의 사진 앱과 맞는지 | #63 |

**실제 아이폰이 있어야 볼 수 있는 것.** 시뮬레이터로만 보기로 했으므로 남는다.

- iCloud 에만 있는 원본을 받는 진행과 실패, 그때의 썸네일. 가짜로만 시험한다.
- 화면 녹화, 화면 공유, AirPlay 가 `isSceneCaptured` 를 바꾸는지.
- MetricKit 의 오류 보고. 시뮬레이터에서는 오지 않는다고 알려져 있으나 애플의 문서에서는 찾지 못했다.
- 넘기기의 속도와 메모리, 손에 닿는 느낌, Face ID.
- 무료 서명으로 앱과 공유 확장을 기기에 까는 것.

## v1 에 없는 것

- 앱 스토어 출시, 동영상, Live Photo 의 재생, 위젯, 앱 여러 창. v1.md 의 [없는 것](v1.md#v1-에-없는-것)도 같다.
