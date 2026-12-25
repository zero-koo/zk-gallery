---
name: zk-gallery
description: 사진만 색을 갖는 안드로이드 갤러리
colors:
  primary: "#1A1A1A"
  surface: "#FAFAFA"
  surface-container-low: "#F4F4F4"
  surface-container: "#EFEFEF"
  surface-container-high: "#E9E9E9"
  on-surface: "#1A1A1A"
  on-surface-variant: "#5C5C5C"
  secondary: "#1A1A1A"
  secondary-container: "#E3E3E3"
  tertiary: "#8A5A00"
  tertiary-fixed-dim: "#FFC94D"
  error: "#B3261E"
  dark-primary: "#E8E8E8"
  dark-surface: "#101010"
  dark-surface-container-low: "#181818"
  dark-surface-container: "#1D1D1D"
  dark-surface-container-high: "#272727"
  dark-on-surface: "#E8E8E8"
  dark-on-surface-variant: "#B4B4B4"
  dark-secondary: "#E8E8E8"
  dark-secondary-container: "#3A3A3A"
  dark-tertiary: "#FFC94D"
  dark-error: "#F2B8B5"
typography:
  title-large: { fontFamily: "system", fontSize: "20sp", fontWeight: 600, lineHeight: "28sp", letterSpacing: "0sp" }
  title-medium: { fontFamily: "system", fontSize: "16sp", fontWeight: 600, lineHeight: "24sp", letterSpacing: "0sp" }
  body-large: { fontFamily: "system", fontSize: "16sp", fontWeight: 400, lineHeight: "24sp", letterSpacing: "0sp" }
  body-medium: { fontFamily: "system", fontSize: "14sp", fontWeight: 400, lineHeight: "20sp", letterSpacing: "0sp" }
  label-large: { fontFamily: "system", fontSize: "14sp", fontWeight: 500, lineHeight: "20sp", letterSpacing: "0sp" }
  label-medium: { fontFamily: "system", fontSize: "12sp", fontWeight: 500, lineHeight: "16sp", letterSpacing: "0sp" }
rounded:
  photo: "0dp"
  extra-small: "2dp"
  small: "4dp"
  medium: "8dp"
  large: "12dp"
  extra-large: "20dp"
spacing:
  photo-gap: "2dp"
  sm: "8dp"
  md: "16dp"
  lg: "24dp"
components:
  menu-item-selected: { backgroundColor: "{colors.secondary-container}", textColor: "{colors.secondary}", typography: "{typography.label-medium}" }
  menu-item: { textColor: "{colors.on-surface-variant}", typography: "{typography.label-medium}" }
  top-bar: { backgroundColor: "{colors.surface}", textColor: "{colors.on-surface}", typography: "{typography.title-large}" }
  more-sheet: { backgroundColor: "{colors.surface-container-low}", textColor: "{colors.on-surface}", typography: "{typography.body-large}", rounded: "{rounded.extra-large}" }
---

# zk-gallery 의 모양

위의 값은 라이트이고 `dark-` 가 붙은 것은 다크다. 이름은 Material 의 역할이고, 원본은 `app/src/main/kotlin/com/zerokoo/gallery/core/theme/` 이다. 화면에서는 `MaterialTheme` 의 역할로만 쓰고 색 값을 직접 적지 않는다. 값을 바꾸면 이 문서도 함께 고친다.

## Overview

**사진만 색을 갖는다.** 사진 둘레의 색은 사진의 색을 다르게 보이게 한다. 그래서 앱의 틀은 색이 없는 회색과 먹색으로만 만든다. 화면에 색이 보이면 그것은 사진이거나, 별이거나, 되돌릴 수 없는 일이다.

- 구조와 부품은 Material 3 를 그대로 쓴다. 모양을 새로 만들지 않고 색, 글자, 모서리만 바꾼다.
- 라이트와 다크는 같은 무게로 만든다. 고르지 않으면 기기의 설정을 따른다.
- 배경화면에서 색을 뽑는 Dynamic Color 는 쓰지 않는다. 뽑은 색이 사진 옆에 놓이면 위의 약속이 깨진다.

## Colors

| 쓰는 곳 | 역할 |
|---|---|
| 화면, 위쪽 막대, 메뉴의 바탕 | `surface` |
| 아래에서 올라오는 판 | `surfaceContainerLow` |
| 아직 읽지 못한 사진의 자리, 넘기는 동안의 위쪽 막대 | `surfaceContainer` |
| 대화 상자, 펼침 목록 | `surfaceContainerHigh`, `surfaceContainer` |
| 글, 아이콘 | `onSurface` |
| 덜 중요한 글, 고르지 않은 메뉴 | `onSurfaceVariant` |
| 고른 메뉴의 글과 바탕 | `secondary`, `secondaryContainer` |
| 주된 단추, 고른 사진의 표시 | `primary` |
| 즐겨찾기의 별 | `tertiary` |
| 완전히 지우기, 앨범 지우기, 오류 | `error` |

- 되돌릴 수 있는 일(휴지통으로 보내기)에는 `error` 를 쓰지 않는다.
- 상태를 색으로만 알리지 않는다. 고른 메뉴는 채운 아이콘과 바탕이, 별은 채운 모양이 함께 바뀐다.
- 사진 위에 얹는 글과 아이콘은 사진의 밝기를 알 수 없다. 아래에 `scrim` 을 옅게 깔고 흰색으로 쓴다. 별은 `tertiaryFixedDim` 이다. 격자의 별은 칸의 왼쪽 아래에 16dp 로 두고 둥근 `scrim` 을 깐다. 휴지통에서는 그 자리에 완전히 지워질 날을 적는다.
- 전체 화면은 기기의 테마와 상관없이 `GalleryTheme(darkTheme = true)` 로 두고, 사진의 바탕은 검정(`scrim`)이다. `GalleryTheme` 은 시스템 막대의 아이콘 색을 바꾸지 않는다. 전체 화면처럼 앱과 다른 테마를 쓰는 곳은 있는 동안만 `WindowInsetsControllerCompat` 으로 아이콘 색을 바꾼다. `enableEdgeToEdge` 는 액티비티를 만들 때 한 번만 부른다. 설정에서 고른 테마는 액티비티의 설정에 들어 있어 저절로 따라간다([ADR 0019](docs/adr/0019-the-system-holds-the-chosen-theme.md)).
- 글과 바탕의 대비는 4.5:1 이상이다. `ColorTest` 가 대비와, 별과 오류 말고는 색이 없는지를 본다.

## Typography

기기의 글꼴을 쓴다. 사용자가 고른 글꼴과 크기를 따르고, 글꼴 파일로 앱이 커지지 않는다. 크기는 Material 의 역할로만 고른다.

| 쓰는 곳 | 역할 |
|---|---|
| 위쪽 막대와 대화 상자의 제목 | `titleLarge` |
| 달 머리글, 판과 묶음의 제목 | `titleMedium` |
| 목록의 이름, 빈 화면의 안내 | `bodyLarge` |
| 설명, 앨범의 장수 | `bodyMedium` |
| 단추 | `labelLarge` |
| 메뉴, 달력의 요일과 날짜와 장수, 휴지통의 지워질 날 | `labelMedium` |

- Material 의 기본값에서 바꾼 것은 둘이다. 글자 사이를 모두 0 으로 두고(기본값은 한글이 벌어져 보인다), 제목을 작고 굵게 했다.
- 글을 한 줄로 가정하지 않는다. 글자 크기 200% 에서도 읽혀야 한다.

## Layout

- 창의 너비가 600dp 보다 좁으면 아래 메뉴, 600dp 부터는 옆 메뉴다. 옆 메뉴의 자리는 세로 가운데에 모은다. 펼친 폴드를 두 손으로 들 때 엄지가 닿는 곳이다. 열 수도 같은 너비를 기준으로 따로 기억한다.
- 간격은 4dp 의 배수다. 화면의 좌우 여백은 16dp, 묶음 사이는 24dp 다.
- 사진 격자는 여백 없이 끝까지 채우고 사진 사이만 2dp 띄운다.
- 화면마다 `Scaffold` 와 `TopAppBar` 를 따로 두고, `Scaffold` 가 주는 여백을 쓴다. 메뉴가 차지한 자리는 이미 빠져 있다. 넘기는 내용은 `contentPadding` 으로 주어 시스템 막대 뒤까지 지나가게 한다.
- 누르는 것은 48dp 이상이다.

## Elevation & Depth

그림자 대신 `surfaceContainer` 의 밝기로 층을 나눈다. 메뉴와 화면은 같은 바탕이고 사이에 선을 긋지 않는다. 판과 대화 상자, 빠른 넘기기의 손잡이만 화면 위에 뜬다.

## Shapes

사진의 모서리는 둥글리지 않는다. 틀의 모서리도 Material 보다 작게 두어 사진과 맞춘다.

| 쓰는 곳 | 모서리 |
|---|---|
| 격자, 달력, 전체 화면의 사진 | 0dp |
| 앨범의 표지 | `medium` |
| 카드, 묶음, 빠른 넘기기의 달 표 | `large` |
| 판의 위쪽, 대화 상자 | `extraLarge` |
| 단추, 고른 메뉴의 바탕 | Material 의 기본값(둥근 끝) |
| 빠른 넘기기의 손잡이 | 화면 끝의 반대쪽만 둥근 끝 |

## Components

- **메뉴.** 사진, 달력, 앨범, 더보기. 고르면 아이콘이 채워지고 바탕이 생긴다. 더보기의 점 셋은 채운 모양이 따로 없어 바탕만 생긴다. 더보기에서 연 화면에 있는 동안은 더보기가 고른 상태다.
- **뒤로 가기.** 달력과 앨범에서 뒤로 가면 사진, 그날의 격자에서 뒤로 가면 달력, 앨범의 격자에서 뒤로 가면 앨범, 사진에서 뒤로 가면 앱을 나간다. 고른 사진, 달력, 앨범을 다시 누르면 그 자리의 첫 화면으로 간다. 더보기는 다시 눌러도 판이 열린다. 더보기에서 연 화면은 더보기를 열었던 자리로 돌아간다. 자리를 바꿔도 보던 상태는 남는다.
- **더보기 판.** `ModalBottomSheet` 와 `ListItem`. 넓은 화면에서는 너비가 640dp 에서 멈춘다.
- **위쪽 막대.** 작은 `TopAppBar`. 메뉴의 자리에는 뒤로 가기가 없고, 그 밖의 화면에는 있다. 막대의 높이가 정해져 있어 제목은 한 줄이고, 긴 앨범 이름은 끝을 줄인다. 낭독기는 다 읽는다.
- **고르기.** 위쪽 막대가 같은 높이로 닫기, 「N장 고름」, 단추로 바뀐다. 칸의 왼쪽 위에 24dp 의 둥근 표시가 생긴다. 고르지 않은 것은 옅은 `scrim` 에 흰 테두리이고, 고른 것은 `primary` 바탕에 체크이고 어떤 사진 위에서도 보이게 `onPrimary` 테두리를 두른다. 고른 사진은 둘레를 8dp 씩 줄인다. 줄어든 자리는 화면의 바탕이다. 큰 글자에서는 「N장 고름」만 두 줄까지 쓴다. 내 앨범에서는 끝에 「더 보기」가 붙는다. 320dp 보다 좁은 창에서는 「N장 고름」을 두 줄로 쓰고 별과 「더 보기」만 남긴다.
- **아이콘.** Material Symbols 의 Outlined, 24dp, 굵기 400 을 벡터로 넣는다. 고른 상태만 Fill 1 을 쓴다. 아이콘 글꼴이나 라이브러리를 더하지 않는다. 라이선스는 Apache 2.0 이다.
- **빠른 넘기기.** 격자와 달력에 있다. 넘기는 동안 오른쪽 끝에 붙는 손잡이(32x48dp, 누르는 자리 48dp). 끄는 동안 왼쪽에 달을 적은 표가 붙는다. 그날의 격자에는 달이 하나뿐이라 표가 없다. 둘 다 `surfaceContainerHigh` 다. 아이콘과 글은 `onSurface` 다.
- **달력.** 날짜 칸은 정사각형이고 사이는 2dp 다. 표지의 왼쪽 위에 날짜, 오른쪽 아래에 장수를 `scrim` 60% 위에 흰색으로 쓴다. 바탕은 글 뒤에만 깔아 표지의 색을 가리지 않는다. 사진이 없는 달은 머리글과 날짜를 `onSurfaceVariant` 로 흐리게 둔다. 「날짜 모름」은 맨 위에 한 줄로 두고 표지와 장수를 보인다. 첫 색인을 만드는 동안의 알림줄은 격자와 같은 것이고 요일 위에 있다.
- **앨범.** 표지는 정사각형이고 아래에 이름 두 줄까지와 장수를 둔다. 칸의 너비가 144dp 보다 좁아지지 않는 만큼 놓는다. 휴대폰과 접은 폴드는 두 열, 펼친 폴드는 다섯 열이다. 「전체, 기기 앨범, 내 앨범」은 `FilterChip` 이고 고른 것에 표시가 붙는다. 「새 앨범」은 내 앨범의 첫 칸이다. 사진이 없는 앨범과 「새 앨범」의 표지는 `surfaceContainer` 위의 아이콘이다.
- **앨범에 넣는 판.** 더보기 판과 같은 `ModalBottomSheet` 와 `ListItem`. 맨 위가 「새 앨범」이고 표지는 56dp 다. 전체 화면에서는 어둡다.
- **앨범의 이름 창.** 제목, 글 칸, 단추 둘이 있는 대화 상자. 600dp 보다 낮은 창에서는 키보드에 가리지 않게 글 칸 하나로 줄인다. 제목은 글 칸의 이름이 되고, 취소와 만들기는 글 칸 양 끝의 닫기와 체크 아이콘이 된다.
- **설정과 앱 정보.** 묶음의 제목 아래에 `ListItem` 을 늘어놓는다. 몇 가지 가운데 하나를 고르는 것은 앨범 화면과 같은 `FilterChip`, 켜고 끄는 것은 `Switch` 다. 아이콘과 나누는 줄은 두지 않는다. 넓은 화면에서는 너비가 640dp 에서 멈추고 가운데에 놓인다.
- **빈 화면.** 아이콘이나 그림 없이 안내 한 줄과, 할 일이 있으면 단추 하나를 둔다(`core/ui/Guide`). 글은 `docs/specs/v1.md` 의 표에 있다.
- **권한 화면.** 빈 화면과 같은 모양에 이유를 한 줄 더한다. 메뉴와 위쪽 막대가 없다.
- **움직임.** 자리를 바꿀 때는 앞 화면이 90ms 에 사라지고 다음 화면이 210ms 에 나타난다. 밀지 않는다. 격자에서 전체 화면으로 갈 때만 사진이 이어지듯 커진다. 그 밖에는 Material 부품의 움직임을 그대로 쓰고, 기기에서 애니메이션을 끄면 함께 꺼진다.

## Do's and Don'ts

- 사진을 크게 두고 틀을 줄인다. 막대와 단추를 더하기 전에 전체 화면의 「더 보기」나 메뉴의 「더보기」에 넣을 수 있는지 본다.
- 사진에 테두리, 그림자, 둥근 모서리를 주지 않는다. 표지의 모서리만 예외다.
- 틀에 색을 더하지 않는다. 새 역할이 필요하면 `Color.kt` 와 이 문서를 함께 고친다.
- 그라데이션이나 흐린 유리로 꾸미지 않는다. 유리는 떠 있는 메뉴, 단추, 이름표, 빠른 넘기기, 오늘의 물방울에만 쓴다. 사진, 날짜, 목록, 글의 바탕에는 쓰지 않고 유리 위에 유리를 겹치지 않는다.
- 유리(`core/ui/glass`)는 새 디자인(zk-gallery#28)의 메뉴와 단추에 쓰려고 만든 부품이다. 아직 어느 화면에도 쓰지 않는다. 세기는 `GlassStyle` 에 있고 「유리 다듬기」에서 움직여 본다.
- 아이콘만 있는 단추에는 읽어 줄 이름을 준다. 옆에 글이 있으면 아이콘의 설명은 비운다.
