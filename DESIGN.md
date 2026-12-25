---
name: zk-gallery
description: 사진 위에 물방울 유리가 뜨는 갤러리
colors:
  primary: "#0A5CFF"
  surface: "#F2F5F9"
  surface-container-low: "#FAFBFD"
  surface-container: "#EBEFF6"
  surface-container-high: "#EAEFF6"
  on-surface: "#0B1322"
  on-surface-variant: "#515C70"
  secondary-container: "#0B1322"
  on-secondary-container: "#FFFFFF"
  tertiary: "#8A5A00"
  tertiary-fixed-dim: "#FFC21A"
  error: "#B3261E"
  dark-primary: "#6FA0FF"
  dark-surface: "#05070B"
  dark-surface-container-low: "#0E121A"
  dark-surface-container: "#141923"
  dark-surface-container-high: "#1C222E"
  dark-on-surface: "#F3F6FB"
  dark-on-surface-variant: "#A6B0C2"
  dark-secondary-container: "#F3F6FB"
  dark-on-secondary-container: "#05070B"
  dark-tertiary: "#FFC21A"
  dark-error: "#F2B8B5"
typography:
  headline-large: { fontFamily: "system", fontSize: "30sp", fontWeight: 800, lineHeight: "38sp", letterSpacing: "-0.03em" }
  headline-small: { fontFamily: "system", fontSize: "22sp", fontWeight: 800, lineHeight: "28sp", letterSpacing: "-0.03em" }
  title-large: { fontFamily: "system", fontSize: "20sp", fontWeight: 700, lineHeight: "28sp", letterSpacing: "0sp" }
  title-medium: { fontFamily: "system", fontSize: "16sp", fontWeight: 700, lineHeight: "24sp", letterSpacing: "0sp" }
  body-large: { fontFamily: "system", fontSize: "16sp", fontWeight: 400, lineHeight: "24sp", letterSpacing: "0sp" }
  body-medium: { fontFamily: "system", fontSize: "14sp", fontWeight: 400, lineHeight: "20sp", letterSpacing: "0sp" }
  label-large: { fontFamily: "system", fontSize: "14sp", fontWeight: 600, lineHeight: "20sp", letterSpacing: "0sp" }
  label-medium: { fontFamily: "system", fontSize: "12sp", fontWeight: 600, lineHeight: "16sp", letterSpacing: "0sp" }
  date-number: { fontFamily: "Barlow Semi Condensed", fontWeight: 600 }
rounded:
  extra-small: "8dp"
  small: "12dp"
  medium: "16dp"
  large: "24dp"
  extra-large: "32dp"
spacing:
  photo-gap: "2dp"
  sm: "8dp"
  md: "16dp"
  lg: "24dp"
glass:
  refraction: "38dp"
  edge: "24dp"
  blur: "8dp"
  saturation: 1.5
  glow: 0.32
  light: { tint: "#FFFFFF 60%", brightness: "0.30~1.00", rim: 0.95 }
  dark: { tint: "#121620 64%", brightness: "0.00~0.55", rim: 0.55 }
components:
  menu: { height: "64dp", tabWidth: "72dp", padding: "6dp", margin: "20dp", typography: "{typography.label-medium}" }
  menu-tab-selected: { backgroundColor: "#FFFFFF 80%", textColor: "{colors.primary}" }
  dark-menu-tab-selected: { backgroundColor: "#FFFFFF 16%", textColor: "{colors.dark-on-surface}" }
  more-button: { size: "64dp" }
  more-panel: { width: "236dp", rounded: "34dp", padding: "10dp", rowHeight: "54dp", typography: "{typography.title-medium}" }
---

# zk-gallery 의 모양

위의 값은 라이트이고 `dark-` 가 붙은 것은 다크다. 이름은 Material 의 역할이고, 원본은 `app/src/main/kotlin/com/zerokoo/gallery/core/theme/` 와 `core/ui/glass/GlassStyle.kt` 이다. 화면에서는 `MaterialTheme` 의 역할로만 쓰고 색 값을 직접 적지 않는다. 값을 바꾸면 이 문서와 iOS 의 `ios/Gallery/Resources/Colors.xcassets` 도 함께 고친다.

## Overview

**사진이 화면을 채우고, 그 위에 물방울 유리가 뜬다.** 막대와 바탕으로 사진을 가두지 않는다. 내용은 화면 끝까지 지나가고 메뉴와 단추는 그 위에 비친다.

- 부품의 동작은 Material 3 를 그대로 쓴다. 떠 있는 메뉴와 단추만 유리로 새로 그린다.
- 라이트와 다크는 같은 무게로 만든다. 고르지 않으면 기기의 설정을 따른다.
- 배경화면에서 색을 뽑는 Dynamic Color 는 쓰지 않는다. 파랑이 뜻하는 것이 기기마다 달라진다.

## Colors

바탕과 글은 푸른 기가 아주 옅은 회색이다. **파랑(`primary`)은 오늘, 고른 메뉴, 고른 사진, 주된 단추에만 쓴다.** 다크에서 고른 메뉴는 파랑 대신 흰색이다. 어두운 유리 위의 파랑은 잘 보이지 않는다.

| 쓰는 곳 | 역할 |
|---|---|
| 화면의 바탕 | `surface` |
| 아래에서 올라오는 판, 설정의 묶음 | `surfaceContainerLow` |
| 아직 읽지 못한 사진의 자리, 넘기는 동안의 제목 자리 | `surfaceContainer` |
| 대화 상자, 펼침 목록 | `surfaceContainerHigh`, `surfaceContainer` |
| 글, 아이콘, 고르지 않은 메뉴 | `onSurface` |
| 덜 중요한 글 | `onSurfaceVariant` |
| 고른 칩의 바탕과 글 | `secondaryContainer`, `onSecondaryContainer` |
| 오늘, 고른 메뉴와 사진, 켠 스위치, 주된 단추 | `primary` |
| 대화 상자의 취소, 진행 막대, 쓰는 글 칸의 테두리 | `onSurface` |
| 즐겨찾기의 별 | `tertiary` |
| 켠 즐겨찾기 단추 | `tertiaryFixedDim` |
| 묻는 창의 완전히 지우기와 앨범 지우기, 오류 | `error` |

- 되돌릴 수 있는 일(휴지통으로 보내기)에는 `error` 를 쓰지 않는다.
- 상태를 색으로만 알리지 않는다. 고른 메뉴는 채운 아이콘과 밝은 판이, 별은 채운 모양이 함께 바뀐다.
- 사진 위에 얹는 글과 아이콘은 사진의 밝기를 알 수 없다. 아래에 `scrim` 을 옅게 깔고 흰색으로 쓴다. 격자의 별은 칸의 왼쪽 아래에 흰색 18dp 로 두고, 그 귀퉁이에서 옅어지는 `scrim` 을 깐다. 휴지통에서는 칸의 아래 가운데에 완전히 지워질 날을 적는다. 둥근 모서리에 글이 잘리지 않는 자리다.
- 전체 화면의 단추와 판은 앱의 테마를 따른다. 사진의 바탕만 늘 검정(`scrim`)이고, 그 위의 안내는 `GalleryTheme(darkTheme = true)` 로 둔다. `GalleryTheme` 은 시스템 막대의 아이콘 색을 바꾸지 않는다. 전체 화면처럼 바탕이 앱과 다른 곳은 있는 동안만 `WindowInsetsControllerCompat` 으로 아이콘 색을 바꾼다. `enableEdgeToEdge` 는 액티비티를 만들 때 한 번만 부른다. 설정에서 고른 테마는 액티비티의 설정에 들어 있어 저절로 따라간다([ADR 0019](docs/adr/0019-the-system-holds-the-chosen-theme.md)).
- 글과 바탕의 대비는 4.5:1 이상이다. 바탕 위의 글은 `ColorTest`, 유리 위의 글은 `GlassContrastTest` 와 `MenuContrastTest` 가 본다.

## Glass

유리는 **떠 있는 것**에만 쓴다. 메뉴, 단추, 이름표, 빠른 넘기기, 오늘의 물방울이다. 사진, 날짜, 목록, 글의 바탕에는 쓰지 않는다. 유리 위에 유리를 겹치지 않는다. 더보기 판만 좁은 화면에서 메뉴의 끝을 덮는다. 잠깐 떠 있고 바탕이 진해 뒤의 메뉴가 없어도 어색하지 않다. 그리는 방법은 [ADR 0020](docs/adr/0020-glass-is-drawn-from-one-recording-of-the-backdrop.md) 에 있다.

| 종류(`GlassKind`) | 쓰는 곳 | 위에 쓰는 글 |
|---|---|---|
| `Pane` | 메뉴, 둥근 단추, 이름표 | `onSurface` |
| `Sheet` | 더보기 판처럼 글이 여러 줄인 것. 바탕이 76% 로 진하고 두 배로 흐리다 | `onSurface`, `onSurfaceVariant` |
| `Droplet` | 오늘처럼 뒤의 것을 감싸는 것. 흐리지 않고 휘기만 한다 | 쓰지 않는다 |

- 뒤의 사진이 가장자리에서 휘고, 안쪽은 옅게 흐리고, 왼쪽 위와 오른쪽 아래의 테두리에 빛이 맺힌다. 아래로 옅은 그림자가 진다.
- 어떤 사진 위에서도 글이 읽히게 뒤의 밝기를 정한 범위로 당긴다. 위의 `glass` 의 `brightness` 다.
- 안드로이드 13 부터 휘고, 12 는 흐리기만 하고, 11 은 진한 판이다. 고대비 글자, 높인 색 대비, 투명도나 흐림 줄이기를 켜면 비치지 않는다.
- 세기는 `GlassStyle` 한곳에 있다. 디버그 앱과 함께 깔리는 「유리 다듬기」에서 실제 사진 위에 움직여 보고 옮긴다. 화면마다 다르게 두지 않는다.
- 지도 위에서는 비추지 않고 거의 불투명한 판만 쓴다(`rememberMapBackdrop`). 메뉴와 이름표는 80%, 글이 여러 줄인 판은 88% 다. 지도는 앱이 그리는 그림이 아니라 담을 수 없고, 비치면 길 이름이 글과 섞인다.
- 뒤의 그림과 같은 창에 있어야 한다. 대화 상자나 `ModalBottomSheet` 에는 쓰지 않는다.

## Typography

글은 기기의 글꼴을 쓴다. 사용자가 고른 글꼴과 크기를 따른다. **날짜의 숫자만** Barlow Semi Condensed(`DateNumber`)다. 0 부터 9 까지만 넣어 5KB 다.

| 쓰는 곳 | 역할 |
|---|---|
| 메뉴에서 바로 가는 화면의 제목 | `headlineLarge` |
| 그 밖의 화면과 대화 상자의 제목 | `titleLarge` |
| 달력의 달 이름 | `headlineSmall` |
| 격자의 날짜 띠 | 숫자는 `DateNumber` 30dp, 요일은 `labelMedium` 12dp. 그 사이는 8dp 이고 칸이 작으면 여기부터 줄인다. 글자를 키우면 한 줄뿐인 날의 높이와 띠의 너비에 들어갈 때까지만 커진다 |
| 앨범의 이름, 판과 묶음의 제목, 더보기의 이름 | `titleMedium` |
| 목록의 이름, 빈 화면의 안내 | `bodyLarge` |
| 설명, 장수, 제목 아래의 달 | `bodyMedium` |
| 단추 | `labelLarge`. 사진 위의 유리 단추와 달 표는 `titleMedium` |
| 메뉴, 달력의 요일, 휴지통의 지워질 날 | `labelMedium` |
| 달력의 날짜 | `DateNumber` 18sp. 칸은 글자를 따라 커지지 않으므로 들어갈 때까지 줄인다 |

- 글자 사이는 0 이다. Material 의 기본값은 한글이 벌어져 보인다. 큰 제목과 달력의 달 이름만 -0.03em 으로 좁힌다.
- 글을 한 줄로 가정하지 않는다. 글자 크기 200% 에서도 읽혀야 한다.

## Layout

- 메뉴는 접은 화면과 펼친 화면에서 같은 자리에 뜬다. 사진, 달력, 지도, 앨범은 왼쪽 아래의 알약 하나이고 더보기는 오른쪽 아래의 둥근 단추다. 오른쪽에서 왼쪽으로 읽는 언어에서는 서로 바뀐다.
- 내용은 메뉴 뒤까지 지나가고, 끝까지 넘기면 마지막 줄이 메뉴 위에 놓인다. 메뉴가 가리는 높이는 `LocalMenuSpace` 이고 `TitledScreen` 이 목록의 끝에 더한다. `TitledScreen` 을 쓰지 않는 화면은 스스로 더한다.
- 열 수는 창의 너비 600dp 를 기준으로 따로 기억한다.
- 간격은 4dp 의 배수다. 화면의 좌우 여백은 16dp, 묶음 사이는 24dp 다. 둥근 사진은 글보다 조금 바깥에서 시작한다. 달력의 칸은 15dp(여백 12dp 와 칸의 둘레 3dp), 앨범의 띠는 14dp 다.
- 사진 격자는 날마다 묶는다. 왼쪽 52dp 가 날짜 띠이고 오른쪽 여백은 12dp, 사진 사이는 2dp, 날 사이는 12dp 다. 그날의 격자는 날짜 띠가 없고 좌우 여백이 12dp 다. 처음 열 수는 좁은 화면이 넷, 넓은 화면이 여섯이다.
- 격자의 사진은 제목 뒤로 지나가며 바탕색으로 옅어진다. 맨 위에 있을 때는 옅어지지 않는다. 고르는 동안에도 같다. 알림줄에는 바탕이 있다.
- 누르는 것은 48dp 이상이다. 메뉴의 자리는 창이 292dp 보다 좁을 때만 그보다 좁아진다. 작은 창에서는 둥근 단추와 여백을 먼저 줄인다.
- 지도처럼 바탕이 앱의 것이 아니고 글자가 있는 화면에서는 상태 표시줄의 자리에 `surface` 를 90% 에서 80% 로 깔고 그 아래 16dp 에서 옅어지게 한다.

## Elevation & Depth

그림자는 떠 있는 유리에만 있다. 나머지는 `surfaceContainer` 의 밝기로 층을 나눈다.

## Shapes

| 쓰는 곳 | 모서리 |
|---|---|
| 격자의 하루 묶음 | 24dp. 바깥 귀퉁이에 놓인 칸만 깎는다. 마지막 줄이 다 차지 않으면 그 끝은 각지다 |
| 전체 화면의 사진 | 0dp |
| 달력의 사진 | 20dp. 오늘의 물방울은 26dp |
| 앨범의 띠 | 30dp |
| 「앨범에 넣기」의 표지 | `medium` |
| 설정의 묶음, 알림, 펼침 목록 | `large` |
| 글 칸 | `medium` |
| 고른 사진 | 16dp. 작은 칸에서는 10dp |
| 판의 위쪽, 대화 상자 | `extraLarge` |
| 메뉴, 둥근 단추, 고른 자리, 주된 단추, 빠른 넘기기의 손잡이와 달 표 | 둥근 끝 |
| 지도의 판 | 아래 36dp, 오른쪽 32dp. 안의 사진 묶음은 24dp |
| 더보기 판 | 34dp. 안의 줄은 둥근 끝이고 판과 10dp 떨어져 모서리가 나란하다 |

## Components

- **메뉴.** 자리마다 아이콘 아래에 이름을 둔다. 고르면 아이콘이 채워지고 둘레에 밝은 판이 생긴다. 자리의 너비는 72dp 이고 모자라면 고르게 줄어, 360dp 의 화면에서도 더보기 단추와 겹치지 않는다. 지도에서 묶음을 고르면 좁은 창에서는 판이 메뉴를 대신하고, 넓은 창에서는 더보기 단추가 메뉴 옆 16dp 로 온다. 기기의 글자가 커지면 메뉴도 높아지고, 이름은 가장 긴 것이 그 너비에 들어갈 때까지만 함께 커진다. 네 이름의 크기는 늘 같다. 9dp 보다 작아야 들어가는 좁은 창에서는 이름을 자르지 않고 모두 빼며, 낭독기는 그대로 읽는다.
- **더보기.** 둥근 단추를 누르면 그 자리에서 유리 판으로 펼쳐진다. 즐겨찾기, 휴지통, 설정, 앱 정보가 있고 앞의 둘에는 장수를 적는다. 판 밖을 누르거나 뒤로 가면 닫힌다. 더보기에서 연 화면에 있는 동안은 단추와 그 줄이 고른 상태다.
- **뒤로 가기.** 달력, 지도, 앨범에서 뒤로 가면 사진, 그날의 격자에서 뒤로 가면 달력, 지도의 판이 열려 있으면 판을 닫고, 묶음의 격자에서 뒤로 가면 지도, 앨범의 격자에서 뒤로 가면 앨범, 사진에서 뒤로 가면 앱을 나간다. 고른 자리를 다시 누르면 그 자리의 첫 화면으로 간다. 더보기는 다시 눌러도 판이 열린다. 더보기에서 연 화면은 더보기를 열었던 자리로 돌아간다. 자리를 바꿔도 보던 상태는 남는다.
- **제목.** 높이 64dp 의 줄(`TitleBar`)이고 나누는 줄이나 그림자가 없다. 격자가 아닌 화면은 넘기는 동안 바탕만 조금 짙어진다. 메뉴에서 바로 가는 화면에는 제목만 크게 있고, 그 밖의 화면에는 왼쪽에 52dp 유리의 뒤로 단추가 있다. 제목 옆의 단추도 유리다. 달까지 두 줄을 적을 때는 글자를 1.3배까지만 키운다. 제목은 한 줄이다. 단추에 밀리면 글자를 줄이고, 그래도 모자라면 끝을 줄인다. 낭독기는 다 읽는다.
- **펼침 목록과 알림.** 「더 보기」의 목록과 아래에 뜨는 알림은 Material 의 것에 모서리를 24dp 로 둔다. 목록의 글은 `titleMedium` 이고 좌우 여백은 20dp 다. 알림은 메뉴나 아래의 단추 위에 뜬다.
- **격자.** 제목은 보고 있는 달이고 올해가 아니면 해도 적는다. 이름이 제목인 곳(즐겨찾기, 앨범, 지도의 묶음, 휴지통)에서는 달을 제목 아래에 작게 적는다. 날짜 띠의 숫자는 `onSurface`, 오늘은 `primary`, 요일은 `onSurfaceVariant` 다. 날짜가 제목 뒤로 올라가면 16dp 안에 옅어진다. 제목 옆의 「고르기」는 높이 48dp 의 유리 단추다. 휴지통에는 없다. 누르면 바로 고르기 때문이다.
- **고르기.** 제목 자리에 닫기와 「N장 고름」의 유리(52dp)가 뜬다. 한 장이라도 고르면 아래에 전체 화면과 같은 단추(`PhotoActionBar`)가 뜬다. 공유, 「즐겨찾기」와 「앨범」의 알약, 휴지통이다. 고르는 동안 메뉴는 이 단추에 자리를 내준다. 내 앨범에서만 오른쪽 위에 「더 보기」가 있다. 칸의 오른쪽 위에서 7dp 안쪽에 26dp 의 둥근 표시가 생긴다. 고르지 않은 것은 옅은 `scrim` 에 흰 테두리이고, 고른 것은 `primary` 바탕에 체크다. 고른 사진은 둘레를 8dp 씩 줄이고 줄어든 자리에 `primary` 22% 를 깐다. 52dp 보다 작은 칸에서는 표시가 18dp, 둘레가 4dp 다.
- **휴지통.** 고르기 전에는 제목 옆에 「비우기」, 고르면 아래 가운데에 「되돌리기」와 「완전히 지우기」의 알약이 있다.
- **아이콘.** Material Symbols 의 Rounded, 24dp, 굵기 500 을 벡터로 넣는다. 고른 상태만 Fill 1 을 쓴다. 아이콘 글꼴이나 라이브러리를 더하지 않는다. 라이선스는 Apache 2.0 이다.
- **빠른 넘기기.** 격자와 달력에 있다. 넘기는 동안 오른쪽 끝에서 6dp 안쪽에 뜨는 유리 손잡이(38x58dp). 끄는 동안 왼쪽에 달을 적은 높이 44dp 의 유리 표가 붙는다. 그날의 격자에는 달이 하나뿐이라 표가 없다. 아이콘과 글은 `onSurface` 다.
- **달력.** 화면의 제목은 맨 위에 보이는 달이고, 오른쪽에 「2026년 · 132장」을 적는다. 글자가 크면 해를 뺀다. 「날짜 모름」이 맨 위에 보이는 동안은 「달력」이다. 아래 달은 이름과 장수를 머리글로 두고, 해가 바뀌면 해도 적는다. 사진이 있는 날은 모서리 20dp 의 둥근 사진이고, 날짜는 아래 가운데에 흰색으로 쓴다. 숫자가 놓이는 높이까지 `scrim` 60% 로 어둡게 하고 그 위에서 옅어진다. 그날의 장수는 적지 않고 낭독기만 읽는다. 없는 날은 숫자만 `onSurfaceVariant` 로 쓰고, 사진이 없는 달은 이름도 흐리다. **오늘**은 칸보다 5dp 큰 볼록한 물방울(`GlassKind.Droplet`) 안에 있고, 사진이 없으면 숫자가 `primary` 다. 칸의 너비와 높이의 비는 좁은 화면에서 0.94, 넓은 화면에서 1.3 이다. 「날짜 모름」은 맨 위에 한 줄로 두고 표지와 장수를 보인다. 첫 색인을 만드는 동안의 알림줄은 격자와 같은 것이고 요일 위에 있다.
- **앨범.** 최근 사진 네 장을 이은 띠다. 사진 하나는 너비가 높이의 0.86 배이고 사이는 2dp, 띠의 모서리는 30dp 다. 왼쪽 아래에 유리 이름표를 얹고 이름과 장수를 적는다. 긴 이름은 끝을 줄인다. 좁은 화면은 한 줄, 넓은 화면은 두 줄로 나란히 놓는다. 고른 표지가 있으면 첫 칸이다. 사진이 네 장보다 적으면 칸의 크기는 그대로 두고 남은 자리를 `surfaceContainer` 로 비운다. 없으면 가운데에 아이콘을 둔다. 「전체, 내 앨범, 기기 앨범」은 `FilterChip` 이고 고른 것만 바탕을 글의 색으로 채운다. 바탕이 있고 없음으로 갈리므로 체크는 붙이지 않는다. 「전체」에서는 내 앨범이 먼저다. 「새 앨범」은 오른쪽 위의 52dp 유리 단추이고 어느 것을 고르든 있다.
- **지도.** 화면을 다 채우고 제목 줄이 없다. 왼쪽 위에 48dp 유리 이름표로 「지도 사진 523장」을 적는다. 찍은 곳을 읽는 동안에는 장수 대신 읽은 정도를 적는다. 바탕은 옅은 회색 땅, 흰 길, 노란 큰길, 연두 공원, 하늘색 물이고 다크는 같은 것의 어두운 색이다(`res/raw/map_*.json`). 구글의 로고가 메뉴나 판에 가리지 않게 지도의 여백을 준다.
- **핀.** 물방울 모양의 흰 테두리 안에 둥근 사진이 있고 오른쪽 위에 장수를 적는다. 한 장이면 적지 않는다. 지름은 54dp 에서 96dp 까지 장수를 따라 조금 커진다. 고른 핀은 86dp 이상이고 테두리와 장수가 `primary` 다. 흰 물체라서 라이트와 다크에서 같다. 나뉘고 합쳐질 때 220ms 동안 옮겨 간다.
- **고른 묶음의 판.** 좁은 창에서는 아래에 12dp 띄운 유리 판(모서리 36dp)이 메뉴를 대신하고, 왼쪽 위는 이름표 대신 뒤로 단추다. 너비 760dp 부터는 오른쪽에 340dp 의 판(왼쪽 모서리 32dp, `surface`)이 서고 사진을 세 열로 보인다. 「사진 모두 보기」만 파랗고 「구글 지도」는 회색이다. 지도의 빈 곳을 누르거나 뒤로 가면 닫힌다.
- **전체 화면.** 사진은 비율대로 전체가 보이고 남는 자리는 검정이다. 단추는 모두 유리(`Pane`)이고 한 번 누르면 함께 숨는다. 위에는 52dp 의 뒤로, 날짜와 시각의 알약, 정보가 있다. 날짜는 올해면 요일까지, 아니면 해까지 적는다. 아래에는 64dp 의 공유, 「즐겨찾기」와 「앨범」의 알약, 휴지통이 있다. 다른 앱이 빌려준 사진에는 뒤로와, 아래 가운데의 「공유」 알약만 있다. 좁은 화면에서는 양 끝으로 벌리고 넓은 화면에서는 가운데로 모은다. 알약에 이름이 들어가지 않으면 메뉴처럼 아이콘 아래에 둔다. 켠 별은 밝은 유리에서도 갈리게 아래에 옅은 그림자를 둔다. 시스템 막대의 글은 늘 흰색이고, 단추가 보이는 동안 그 자리에 `scrim` 55% 를 깔고 그 밖으로 옅어지게 한다.
- **사진 띠.** 아래 단추에서 14dp 위에 뜨는 높이 62dp, 모서리 22dp 의 유리다. 사진은 33x48dp 에 모서리 10dp, 사이는 3dp 다. 보고 있는 사진은 50dp 로 넓고 모서리 16dp 에 흰 테두리 2dp 를 두른다. 넘기는 동안 두 사진의 너비와 테두리가 함께 바뀐다. 너비는 좁은 화면이 326dp, 넓은 화면이 506dp 이고 사진이 적으면 줄어든다. 맨 앞이나 맨 뒤의 사진을 볼 때는 한쪽이 빈다.
- **앨범에 넣는 판.** `ModalBottomSheet` 와 `ListItem`. 넓은 화면에서는 너비가 640dp 에서 멈춘다. 맨 위가 「새 앨범」이고 표지는 56dp 다.
- **앨범의 이름 창.** 제목, 글 칸, 단추 둘이 있는 대화 상자. 600dp 보다 낮은 창에서는 키보드에 가리지 않게 글 칸 하나로 줄인다. 제목은 글 칸의 이름이 되고, 취소와 만들기는 글 칸 양 끝의 닫기와 체크 아이콘이 된다.
- **설정과 앱 정보.** 묶음마다 제목을 위에 적고, 줄은 모서리 24dp 의 `surfaceContainerLow` 덩어리(`Group`) 하나에 모은다. 몇 가지 가운데 하나를 고르는 것은 앨범 화면과 같은 `FilterChip`, 켜고 끄는 것은 `Switch` 다. 아이콘과 나누는 줄은 두지 않는다. 넓은 화면에서는 너비가 640dp 에서 멈추고 가운데에 놓인다.
- **빈 화면.** 아이콘이나 그림 없이 안내 한 줄과, 할 일이 있으면 단추 하나를 둔다(`core/ui/Guide`). 글은 `docs/specs/v1.md` 의 표에 있다.
- **권한 화면.** 빈 화면과 같은 모양에 이유를 한 줄 더한다. 메뉴와 제목이 없다.
- **움직임.** 자리를 바꿀 때는 앞 화면이 90ms 에 사라지고 다음 화면이 210ms 에 나타난다. 밀지 않는다. 격자에서 전체 화면으로 갈 때만 사진이 이어지듯 커진다. 그 밖에는 Material 부품의 움직임을 그대로 쓰고, 기기에서 애니메이션을 끄면 함께 꺼진다.

## Do's and Don'ts

- 사진을 크게 두고 틀을 줄인다. 막대와 단추를 더하기 전에 전체 화면의 「더 보기」나 메뉴의 「더보기」에 넣을 수 있는지 본다.
- 파랑을 꾸미는 데 쓰지 않는다. 화면에 파랑이 보이면 오늘이거나, 고른 것이거나, 주된 단추다.
- 유리를 글이나 목록의 바탕으로 쓰지 않는다. 유리의 수가 늘면 사진을 넘기는 속도를 다시 잰다.
- 아이콘만 있는 단추에는 읽어 줄 이름을 준다. 옆에 글이 있으면 아이콘의 설명은 비운다.
- 새 색이나 역할이 필요하면 `Color.kt`, `Colors.xcassets`, 이 문서를 함께 고친다.

## iOS

이 문서는 안드로이드의 모양이고, iOS 도 색의 값과 역할, 구성, 여백, 모서리를 그대로 따른다. dp 와 sp 는 pt 로 읽는다. 다른 것은 아래와 같다. 까닭은 [iOS 스펙](docs/specs/ios-v1.md#메뉴와-테마-55)에 있다.

- **유리와 움직임.** 시스템의 Liquid Glass 와 화면 전환을 쓴다. 위의 `glass` 값과 `GlassKind` 는 안드로이드의 것이다.
- **글자.** 시스템 글꼴이고 크기는 Dynamic Type 을 따른다. 줄 높이도 시스템을 따른다. 화면의 제목은 시스템의 큰 제목과 막대를 그대로 쓴다. 날짜의 숫자는 같은 Barlow Semi Condensed 다.
- **아이콘과 부품.** SF Symbols 와 시스템의 부품을 쓴다. 달력은 채운 모양이 없어 색과 판으로 고른 것을 알린다. 판에는 흰 바탕에서도 보이게 옅은 그림자를 준다. Material 의 이름은 역할로만 읽는다.
- **지도.** 바탕은 애플 지도의 라이트와 다크이고, 그 위에서도 비치는 유리를 쓴다.
- **메뉴.** 메뉴의 자리에서 뒤로 가면 사진으로 가는 규칙이 없다. 더보기의 휴지통에는 장수를 적지 않는다. 이름은 18pt 까지만 커진다.
- **격자.** 제목은 보이는 달이고, 위쪽 막대 뒤의 사진은 흐려진다. 빠른 넘기기의 손잡이와 달은 시스템의 유리다.
- **앱 아이콘.** 이은 사진 네 장 위에 물방울 유리를 얹었다. 원본은 `ios/Gallery/AppIcon.icon` 이고 Icon Composer 로 연다. 다크와 색을 입힌 모양은 시스템이 이것으로 만든다.
