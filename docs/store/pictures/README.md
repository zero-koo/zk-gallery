# 스토어의 그림 만들기

앱 아이콘, 대표 그림, 휴대폰과 폴더블의 화면을 다섯 언어로 만든다. 규격과 장면은 [스토어 글과 그림](../listing.md#만들-그림)에 있다. 만든 것은 모두 `build/store/` 에 놓이고 레포에는 넣지 않는다.

[uv](https://docs.astral.sh/uv/)와 안드로이드 16 구글 API 에뮬레이터가 있어야 한다. 에뮬레이터는 빈 것을 새로 만들어 쓴다. 앱의 자료와 `DCIM/Camera`, `Download` 의 `IMG_` 사진을 지우고 시계와 화면의 크기를 바꾼다.

```sh
./gradlew :app:assembleBenchmark                     # 줄인 릴리스와 같고 광고가 꺼진 앱
uv run docs/store/pictures/photos.py                 # 시험 사진을 받는다. 39MB
uv run docs/store/pictures/shoot.py --serial emulator-5660
uv run docs/store/pictures/draw.py                   # 아이콘과 대표 그림. 글꼴을 shoot.py 가 가져오므로 그 뒤에 한다
uv run docs/store/pictures/check.py --sheet          # 규격을 보고, 언어마다 모아 본 한 장을 만든다
```

한 언어에 2분쯤 걸린다. 몇 장만 다시 찍으려면 `--prepared --languages ja --scenes phone-2-calendar` 처럼 고른다.

| 파일 | 담은 것 |
|---|---|
| `photos.csv` | 시험 사진의 찍은 때, 폴더, 앨범, 즐겨찾기, 지은이, 라이선스, 받은 곳 |
| `words.json` | 언어마다의 앨범 이름과 대체 글 |

## 광고를 켠 앱을 낼 때

개인정보 안내(`phone-6-privacy`)의 글은 광고가 꺼진 앱과 켠 앱이 다르다. 꺼진 앱의 글에는 광고가 없다고 적혀 있어, 켠 앱의 스토어에 올리면 사실과 다르다. 켠 앱을 낼 때는 이 장면을 시험 광고로 만든 앱에서 찍어 바꾼다.

```sh
./gradlew :app:assembleBenchmark -Pads=test
uv run docs/store/pictures/shoot.py --serial emulator-5660 --ads --scenes phone-6-privacy
```

찍은 것은 `build/store/pictures-with-ads/` 에 놓인다. 다음에 광고가 꺼진 앱을 찍으려면 앱을 다시 만든다. 사진, 달력, 앨범의 장면에도 광고의 자리가 없어 광고 없애기를 산 앱의 모습이다. 그대로 쓸지는 내기 전에 정한다.

## 시험 사진

모두 위키미디어 공용의 CC0 사진이다. Unsplash 가 CC0 를 쓰던 2017-06-05 전에 올라왔는지 공용의 검토자가 아직 보지 않은 것은 쓰지 않는다. `photos.py` 가 받을 때마다 라이선스와 검토를 다시 묻고, 달라졌으면 멈춘다. 사진을 더할 때는 사람, 동물, 상표, 번호판, 예술 작품이 없는지 크게 열어 본다.

찍은 때는 지어낸 것이다. 격자와 달력이 차 보이게 나눴고, 에뮬레이터의 시계를 2026-10-31 로 맞춰 「오늘」이 늘 같은 자리에 온다.
