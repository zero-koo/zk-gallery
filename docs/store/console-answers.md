# Play Console 양식의 답

**광고를 켠 앱의 답이다.** 스토어에는 켠 앱을 낸다. 끈 채 내면 [이 방법](../specs/release.md#광고를-끈-채-낸다면)을 따른다.

「앱 콘텐츠」 쪽의 양식에 이대로 답한다. 규칙은 2026-12-25 에 확인했다. Console 에 들어가지 않고 썼으므로 질문의 글과 순서는 다를 수 있다. 여기에 없는 질문이 나오면 아래의 근거를 보고 답한다. 권한, 의존성, 저장하는 것, 내보내는 것을 바꾸면 이 문서와 [개인정보처리방침](privacy-policy.md)도 고친다.

## 근거

| 사실 | 어디서 보나 |
|---|---|
| 인터넷은 구글 지도, 광고, 결제의 SDK 만 쓴다. 지도 화면을 열기 전에는 지도 SDK 를, 사지 않은 것을 알기 전에는 광고 SDK 를 만들지 않는다 | [ADR 0024](../adr/0024-only-the-map-uses-the-internet.md), [ADR 0034](../adr/0034-ads-at-the-top-and-one-purchase-removes-them.md), `feature/map/MapScreen.kt`, `core/ads`. 광고는 번호 파일이 있는 릴리스에만 있다(`BuildConfig.HAS_ADS`). 권한의 목록은 `check*Permissions`(`app/build.gradle.kts`)가 본다 |
| 릴리스의 합친 권한은 사진 읽기 셋, 사진을 찍은 곳 읽기(`ACCESS_MEDIA_LOCATION`), 인터넷(`INTERNET`), 구글 플레이 결제(`com.android.vending.BILLING`), WorkManager 의 넷(`WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`), AndroidX 가 앱 안에서만 쓰는 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 이다 | 빌드가 만든 `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml` |
| 기기가 지금 있는 위치를 읽지 않는다. 위치 권한이 없다 | `ManifestHardeningTest` |
| 사진을 찍은 곳은 사용자가 켠 동안에만 읽어 앱 안에 두고, 끄면 지운다 | [ADR 0022](../adr/0022-places-are-read-only-while-turned-on.md), `data/room/entity/PhotoPlaceEntity.kt`, `PlaceIndexerTest` |
| 광고 라이브러리(`ads-mobile-sdk`)와 결제 라이브러리(`billing`)가 있다. 분석과 로그인 라이브러리는 없다 | `app/build.gradle.kts` 의 `dependencies`. LeakCanary 는 `debugImplementation` 이라 릴리스에 없다 |
| 색인에는 번호, 때, 폴더 번호만 둔다 | `data/room/entity/PhotoIndexEntity.kt` |
| 즐겨찾기와 내 앨범, 태그는 앱 안에 둔다 | `data/room/entity/FavoriteEntity.kt`, `AlbumEntity.kt`, `AlbumMemberEntity.kt`, `TagEntity.kt`, `TagMemberEntity.kt` |
| 설정은 앱 안에 둔다 | `GridSettingsRepositoryImpl.kt`, `ThemeRepositoryImpl.kt` |
| 미리보기는 앱의 캐시에 100MB 까지 두고, 권한이 모두 꺼지면 비운다 | `core/image/di/ImageModule.kt`, `app/PhotoAccessViewModel.kt` 의 `forgetPhotos` |
| 백업과 기기 옮기기에서 뺀다 | `allowBackup=false`, `res/xml/data_extraction_rules.xml` |
| 사진과 이름, 찍은 곳을 광고에 넘기지 않는다. 맞춤 광고, 광고 ID, 대략의 위치 권한을 쓰지 않는다 | `core/ads/GoogleAds.kt`, `ModuleBoundaryTest`, `ManifestHardeningTest`, 나가는 요청을 풀어 본 기록([ADR 0034](../adr/0034-ads-at-the-top-and-one-purchase-removes-them.md#약속을-지키는-것)) |
| 산 것은 샀는지만 기기에 적는다 | `data/repository/AdFreeRepositoryImpl.kt` |
| 사진은 공유 창으로만 나간다 | `core/ui/SharePhoto.kt` |
| 고른 핀 한 곳의 좌표는 단추를 누를 때만 구글 지도 앱으로 나간다 | `feature/map/GoogleServices.kt` 의 `openGoogleMaps` |
| 오류 기록은 꺼진 채로 시작하고, 이름과 메시지를 적지 않고, 공유할 때만 나간다 | `data/crash/CrashHandler.kt`, `CrashRedactor.kt`, `feature/settings/CrashLogScreen.kt` |

## 데이터 안전

- 정해진 사용자 자료를 모으거나 나누나: **예**. 앱이 아니라 구글 지도와 광고의 SDK 가 모으지만, 구글은 SDK 가 모으는 것도 적으라고 한다.
- 보내는 동안 암호화하나: **예**. 평문은 `network_security_config` 가 막는다.
- 지워 달라고 할 길이 있나: **아니요**. 개발자가 가진 자료가 없다.
- 개인정보처리방침의 주소: 웹에 올린 주소.

구글이 적어 둔 [Maps SDK 가 모으는 것](https://developers.google.com/maps/documentation/android-sdk/play-data-disclosure)을 양식의 이름에 맞추면 이렇다. 2026-12-25 에 보았다. 양식을 낼 때 다시 본다. 구글은 어느 칸을 고를지 정해 주지 않으므로 오른쪽 칸은 우리의 판단이고, 내기 전에 오너가 본다.

| SDK 가 모으는 것 | 양식의 칸 |
|---|---|
| 스택 추적과 오류의 지표 | 앱 정보 및 성능 > 비정상 종료 로그, 진단 |
| 요청에 딸린 기기 모델과 OS, IP 주소 | 앱 정보 및 성능 > 진단. IP 주소로 대략적인 위치를 짐작한다고 구글이 적었으면 위치 > 대략적인 위치도 고른다 |
| 지도를 움직이고 키운 것 | 앱 활동 > 앱 상호작용 |
| 이 앱의 지도에서만 쓰는 가명 번호 | 기기 또는 기타 ID |

지도만 보면 넷 모두 「모음」이고, 까닭은 「앱 기능」과 「분석」이고, 지도를 켜지 않으면 모으지 않으므로 「선택」이다. 구글은 우리 대신 처리하는 곳이라 「나눔」은 고르지 않는다.

[광고 SDK 가 모으는 것](https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure)은 구글이 「모으고 나눈다」고 적었다. 2026-12-27 에 보았다.

| SDK 가 모으는 것 | 양식의 칸 |
|---|---|
| IP 주소. 기기의 대략의 위치를 짐작하는 데 쓸 수 있다 | 위치 > 대략적인 위치 |
| 앱을 켠 것, 광고를 보고 누른 것 | 앱 활동 > 앱 상호작용 |
| 앱이 켜지는 시간, 멈춤, 전력 같은 성능 | 앱 정보 및 성능 > 진단 |
| 앱 세트 ID 와, 기기에 로그인한 계정에 딸린 번호. 광고 ID 는 권한을 빼서 읽지 못한다 | 기기 또는 기타 ID |

넷 모두 「모음」과 「나눔」이고, 까닭은 「광고 또는 마케팅」, 「분석」, 「사기 예방, 보안, 규정 준수」다. 사지 않은 사람이 끌 수 없으므로 「필수」다. 지도와 같은 칸에 들어가는 것은 한 칸에 하나만 고를 수 있으니 둘을 합쳐 넓은 쪽(「나눔」, 「필수」)으로 답한다. SDK 의 오류 보고는 껐지만 지도가 비정상 종료 로그를 모으므로 그 칸은 지도의 것으로 고른다.

결제는 구글 플레이가 한다. 결제 라이브러리가 구글에 알리는 것은 「진단」에 넣는다. 라이브러리가 모으는 것을 구글이 따로 적은 쪽은 찾지 못했다. 산 기록은 앱이 기기 밖으로 보내지 않는다.

구글의 [데이터 안전 안내](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en)로 보면 이렇다.

- 「모으기」는 자료를 앱에서 기기 밖으로 보내는 것이다. 기기 안에서만 읽고 처리하는 것은 적지 않아도 된다. 색인, 앨범, 태그, 미리보기, 찍은 곳, 오류 기록이 여기에 든다.
- 「나누기」에는 기기 안의 다른 앱에 건네는 것도 든다. 다만 사용자가 스스로 하고, 나가는 것을 아는 일은 적지 않아도 된다. 사진과 오류 기록의 공유, 고른 핀을 구글 지도 앱에서 여는 것이 여기에 든다.
- 개인정보처리방침의 주소를 넣어야 한다. 내부 테스트에만 있는 앱은 데이터 안전 난에 나오지 않는다.
- 구글 플레이가 따로 모으는 오류 보고를 적으라는 말은 이 안내에서 찾지 못했다. 앱이나 그 라이브러리가 보내는 것이 아니므로 적지 않는다.

## 사진과 동영상 권한

`READ_MEDIA_IMAGES` 를 쓰려면 신고해야 한다. [사진과 동영상 권한 안내](https://support.google.com/googleplay/android-developer/answer/14115180?hl=en)는 갤러리처럼 모든 사진을 관리하는 앱을 넓은 권한이 필요한 예로 든다. 동영상 권한은 쓰지 않는다.

쓰는 까닭의 답이다. 이 칸의 글자 제한은 공개 문서에서 찾지 못해 250자 아래로 썼다.

한국어(158자)

```text
zk-gallery 는 갤러리 앱입니다. 기기의 모든 사진을 시간순 격자, 달력, 앨범으로 보여 주고 공유와 휴지통으로 관리하는 것이 핵심 기능입니다. 사진 선택 도구는 고른 몇 장만 주므로 이 기능을 할 수 없습니다. 일부 사진만 허용한 사용자도 그 사진으로 앱을 쓸 수 있습니다.
```

영어(242자)

```text
zk-gallery is a gallery app. Its core function is showing and managing all photos on the device by date, calendar, and album. The photo picker returns only a few chosen photos. Users who allow only some photos can still use the app with them.
```

- 앱을 보여 주는 영상을 달라고 할 수 있다. [권한 신고 안내](https://support.google.com/googleplay/android-developer/answer/9214102?hl=en)는 모든 신고에 유튜브나 mp4 주소가 필요하다고 한다. 사진 권한의 양식에도 있는지는 확인하지 못했다. 달라고 하면 권한 허용, 격자, 달력, 앨범, 휴지통을 차례로 녹화한다. 전체 화면은 녹화를 막아 검게 나온다.
- 심사는 몇 주까지 걸릴 수 있다고 한다.
- Play 의 사전 검사가 API 33 이하에 없는 `READ_MEDIA_VISUAL_USER_SELECTED` 를 지적할 수 있다. 무시되는 선언이라 그대로 둔다.

포그라운드 서비스의 신고를 물으면, 앱은 포그라운드 서비스를 시작하지 않는다고 답한다. 권한은 WorkManager 가 더한 것이고 첫 색인도 보통 작업이다([ADR 0004](../adr/0004-sync-walks-mediastore-outside-the-transaction.md)).

## 콘텐츠 등급

등급은 답을 내면 기관마다 정한다([콘텐츠 등급 안내](https://support.google.com/googleplay/android-developer/answer/9859655?hl=en)). 질문은 Console 에서만 보여 확인하지 못했다. 앱의 사실은 이렇다. 연락받을 이메일을 넣어야 한다.

- 게임이 아니라 도구 앱이다.
- 폭력, 성, 욕설, 약물, 도박의 내용이 없다. 앱이 넣어 주는 사진도 없다. 사용자의 사진만 보여 준다.
- 앱 안에서 사용자끼리 말하거나 콘텐츠를 주고받지 못한다. 공유는 안드로이드의 공유 창으로 다른 앱에 건네는 것이다.
- 사용자의 위치를 다른 사람에게 알리지 않는다.
- 앱 안에서 디지털 상품 하나(광고 없애기)를 산다. 무작위 상품은 없다. 광고가 있고 등급은 G 까지만 받는다. 인터넷은 지도와 광고, 결제에만 쓴다.

## 나머지 양식

| 양식 | 답 |
|---|---|
| 광고 | **있음**. 사진, 달력, 앨범 화면의 위에 배너 하나 |
| 로그인 정보 | 특별히 들어가야 하는 곳이 없음 |
| 대상 연령 | 「18세 이상」만 고른다. 어린이를 위해 만들지 않았고, 어린이가 든 나이를 고르면 [가족 정책](https://support.google.com/googleplay/android-developer/answer/9867159?hl=en)이 더해진다. 미성년자를 막는 칸은 켜지 않는다 |
| 뉴스, 금융, 건강, 정부 앱 | 물으면 아님 |
| 광고 ID | 쓰지 않음. 광고 SDK 가 더하는 `AD_ID` 를 매니페스트에서 뺐다. 광고가 있는데 쓰지 않는다고 답하면 Console 이 경고할 수 있다. 맞춤 광고를 받지 않으므로 그대로 둔다 |
