# iOS 의 사진, 앨범, 즐겨찾기, 휴지통은 사진 앱의 것을 쓴다

iOS 앱은 사진 라이브러리(PhotoKit)를 하나뿐인 원본으로 쓴다. 내 앨범과 즐겨찾기를 앱에 따로 담지 않고 사진 앱의 앨범과 즐겨찾기를 읽고 고친다. 지운 사진은 사진 앱의 「최근 삭제된 항목」으로 간다. 2026-12-26 에 오너가 정했다. 색인도 두지 않는다. 안드로이드의 [ADR 0001](0001-mediastore-is-the-source-and-room-holds-a-slim-index.md) 과 다르다.

안드로이드가 즐겨찾기와 앨범을 Room 에 담은 것은 MediaStore 에 사용자의 앨범이 없어서다. iOS 는 모든 앱이 같은 앨범과 즐겨찾기를 읽고 고친다. 따로 담으면 같은 이름의 것이 둘이 되어 서로 어긋난다.

## 색인을 두지 않는다

- 앨범과 즐겨찾기가 라이브러리에 있으니 데이터베이스에 남는 것은 날짜와 찍은 곳뿐이다. 둘 다 `PHAsset` 의 속성(`creationDate`, `addedDate`, `location`)이라 사진 파일을 열지 않고 읽는다.
- 화면은 모든 사진의 얇은 목록을 메모리에 두고 거기서 센다. [ADR 0013](0013-the-grid-reads-every-photo-as-a-slim-list.md) 과 같은 생각이다. 달력과 지도도 이 목록을 쓴다.
- `PHFetchResult` 는 묶음으로 나눠 읽고 멀리 있는 것은 버린다([문서](https://developer.apple.com/documentation/photos/phfetchresult)). 목록은 앞에서부터 한 번 훑어 만들고, 화면 스레드에서 훑지 않는다.
- 사진 2만 장을 훑는 데 시뮬레이터에서 처음 0.5초, 다시 읽을 때 0.35초까지 걸렸다([잰 값](../specs/performance.md#ios-의-격자-57)). 그래서 한 번에 다 읽는다. 실제 아이폰에서 느리면 앞의 수백 장을 먼저 보이고, 그래도 느릴 때만 색인을 다시 본다. 사진 라이브러리는 어디까지 읽었는지 적은 표(`PHPersistentChangeToken`)로 바뀐 것만 알려 줄 수 있다.

## 휴지통은 읽을 수 없다

「최근 삭제된 항목」을 여는 공개 API 가 없다. SDK 26.5 의 앨범 종류(`PHAssetCollectionSubtype`)에도, 사진의 속성(`PHAsset`)에도 지운 것을 가리키는 말이 없다. 애플의 직원도 개발자 포럼에서 그런 API 가 없고([777050](https://developer.apple.com/forums/thread/777050)) 일부러 두지 않았다고([816828](https://developer.apple.com/forums/thread/816828)) 답했다. 그래서 휴지통 화면은 사진 앱에서 되돌리는 방법만 보인다.

지울 때는 iOS 가 확인 창을 띄운다. 앱이 끌 수 없고, 변경 묶음(`performChanges`) 하나에 한 번이다([문서](https://developer.apple.com/documentation/photos/phphotolibrary/performchanges(_:completionhandler:))).

## 고르지 않은 것

- **앨범과 즐겨찾기를 앱에만 담기.** 사진 앱에서 만든 앨범이 보이지 않고, 앱을 지우면 함께 사라진다.
- **앱 안에 휴지통을 만들기.** 지운 척 가려 두면 사진 앱에는 그대로 있다. 사본을 옮겨 두면 사진이 두 벌이 되고 iCloud 와 어긋난다.

## 따라오는 것

- iCloud 사진을 켠 사람은 여기서 지우거나 별을 주거나 앨범을 고치면 다른 기기에서도 바뀐다([애플](https://support.apple.com/ko-kr/108782)). 앱이 막지 않는다.
- 되돌리기, 완전히 지우기, 비우기, 휴지통의 장수, 사진마다 지워질 날이 iOS 에는 없다.
- 없는 사진을 가리는 일([ADR 0011](0011-only-photos-proven-deleted-leave-user-records.md))이 필요 없다. 앱에 남는 기록은 고른 표지와 태그뿐이고, 보이지 않아도 지우지 않는다([ADR 0033](0033-ios-tags-point-at-local-identifiers-and-are-never-cleaned.md)).
- 사진 앱에는 앨범의 표지를 바꾸는 공개 API 가 없다. 고른 표지만 앱에 담고 사진 앱에는 보이지 않는다.
- 고른 사진만 허용했으면 이 앱이 만든 앨범만 보이고 고칠 수 있다([WWDC21](https://developer.apple.com/videos/play/wwdc2021/10046/)).
- 앱을 지워도 앨범과 즐겨찾기는 사진 앱에 남는다.
