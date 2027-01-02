# /// script
# requires-python = ">=3.11"
# dependencies = ["pillow==11.3.0"]
# ///
"""에뮬레이터에 시험 사진을 넣고 언어마다 스토어의 화면을 찍는다. 쓰는 법은 README.md 에 있다.

앱의 자료를 지우고 시계와 화면의 크기를 바꾸므로 실제 기기에서는 돌지 않는다.
"""

import argparse
import io
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from collections.abc import Callable
from dataclasses import dataclass
from pathlib import Path

from PIL import Image

from common import LANGUAGES, OUT, PHOTOS, REPO, WORDS, Language, read_photos, string

APP = "com.zerokoo.gallery.benchmark"
ACTIVITY = f"{APP}/com.zerokoo.gallery.app.MainActivity"
DATABASE = f"/data/data/{APP}/databases/gallery.db"
APK = REPO / "app/build/outputs/apk/benchmark/app-benchmark.apk"
# 목록의 가장 최근 사진을 찍은 날의 저녁. 달력의 「오늘」이 늘 같은 자리에 온다.
NOW = "103118002026.00"
DENSITY = 420
WAIT = 40


@dataclass(frozen=True)
class Shown:
    """찍을 앱의 언어와, 광고를 켠 앱인지."""

    language: Language
    ads: bool


def is_photo(node: dict) -> bool:
    """격자의 사진. 이름이 있고 정사각형인 것은 사진뿐이다."""
    left, top, right, bottom = node["box"]
    width, height = right - left, bottom - top
    return bool(node["content-desc"]) and not node["resource-id"] and width > 100 and abs(width - height) <= 2


class Device:
    def __init__(self, serial: str):
        home = os.environ.get("ANDROID_HOME", Path.home() / "Library/Android/sdk")
        self.adb = [str(Path(home) / "platform-tools/adb"), "-s", serial]
        if not serial.startswith("emulator-"):
            raise SystemExit("에뮬레이터에서만 찍는다.")

    def run(self, *args: str) -> bytes:
        done = subprocess.run([*self.adb, *args], capture_output=True)
        if done.returncode:
            raise SystemExit(f"adb {args[0]} 이 실패했다: {(done.stderr or done.stdout).decode()[-500:]}")
        return done.stdout

    def shell(self, command: str) -> str:
        return self.run("shell", command).decode()

    def nodes(self) -> list[dict]:
        # 화면이 움직이는 동안에는 트리를 쓰지 못하고 앞의 파일이 남는다.
        xml = self.shell(
            "rm -f /data/local/tmp/w.xml; uiautomator dump /data/local/tmp/w.xml >/dev/null 2>&1; cat /data/local/tmp/w.xml || true"
        )
        if not xml.startswith("<?xml"):
            return []
        return [
            node.attrib | {"box": tuple(map(int, re.findall(r"\d+", node.attrib["bounds"])))} for node in ET.fromstring(xml).iter("node")
        ]

    def find(self, what: str, matches: Callable[[dict], bool], nth: int = 0) -> tuple[int, int]:
        end = time.monotonic() + WAIT
        while time.monotonic() < end:
            found = [node["box"] for node in self.nodes() if matches(node)]
            if len(found) > nth:
                left, top, right, bottom = found[nth]
                return (left + right) // 2, (top + bottom) // 2
        raise SystemExit(f"{what} 이 보이지 않는다.")

    def tap(self, place: tuple[int, int]) -> None:
        self.shell(f"input tap {place[0]} {place[1]}")

    def tap_tag(self, tag: str) -> None:
        self.tap(self.find(tag, lambda node: node["resource-id"] == tag))
        time.sleep(0.5)

    def tap_text(self, text: str) -> None:
        self.tap(self.find(text, lambda node: node["text"] == text))
        time.sleep(0.5)

    def photo(self, nth: int) -> tuple[int, int]:
        return self.find(f"{nth}번째 사진", is_photo, nth)

    def picture(self) -> Image.Image:
        """화면이 멈춘 뒤의 그림. 사진이 늦게 나올 수 있어 넉 장이 잇달아 같을 때까지 기다린다."""
        end = time.monotonic() + WAIT
        last, same = b"", 0
        while time.monotonic() < end:
            seen = self.run("exec-out", "screencap", "-p")
            same = same + 1 if seen == last else 0
            if same == 3:
                return Image.open(io.BytesIO(seen)).convert("RGB")
            last = seen
            time.sleep(0.4)
        raise SystemExit("화면이 멈추지 않는다.")


# 장면을 여는 함수는 그 화면에 닿은 것을 보고 끝난다. 누름을 잃으면 앞의 화면이 찍힌다.


def open_tab(device: Device, tag: str) -> None:
    device.tap_tag(tag)
    device.find(f"고른 {tag}", lambda node: node["resource-id"] == tag and node["selected"] == "true")


def calendar(device: Device, _: Shown) -> None:
    open_tab(device, "tab-Calendar")


def albums(device: Device, _: Shown) -> None:
    open_tab(device, "tab-Albums")


def select(device: Device, _: Shown) -> None:
    device.tap_tag("select")
    places = [device.photo(nth) for nth in (0, 1, 3, 6, 9, 12)]
    for place in places:
        device.tap(place)
        time.sleep(0.2)
    device.find("고른 사진 여섯 장", lambda node: is_photo(node) and node["selected"] == "true", len(places) - 1)


def viewer(device: Device, _: Shown) -> None:
    device.tap(device.photo(3))
    device.find("사진 띠", lambda node: node["resource-id"] == "filmstrip")


def privacy(device: Device, shown: Shown) -> None:
    device.tap_tag("more")
    device.tap_tag("more-About")
    device.tap_text(string(shown.language, "privacy"))
    promise = string(shown.language, "privacy_promise_detail_with_ads" if shown.ads else "privacy_promise_detail")
    device.find("광고를 켜고 끈 것에 맞는 안내", lambda node: node["text"] == promise)


@dataclass(frozen=True)
class Scene:
    name: str
    size: tuple[int, int]
    steps: Callable[[Device, Shown], None] = lambda *_: None
    dark: bool = False


PHONE, OPEN, CLOSED, SQUARE = (1080, 1920), (2448, 1836), (1230, 1968), (1836, 1836)
SCENES = [
    Scene("phone-1-photos", PHONE),
    Scene("phone-2-calendar", PHONE, calendar),
    Scene("phone-3-albums", PHONE, albums),
    Scene("phone-4-select", PHONE, select),
    Scene("phone-5-viewer", PHONE, viewer),
    Scene("phone-6-privacy", PHONE, privacy),
    Scene("phone-7-dark", PHONE, dark=True),
    Scene("fold-1-photos", OPEN),
    Scene("fold-2-closed", CLOSED),
    Scene("fold-3-calendar", SQUARE, calendar),
    Scene("fold-4-albums", OPEN, albums),
]


def prepare(device: Device, apk: Path) -> None:
    device.run("root")
    device.run("wait-for-device")
    for setting in (
        "global auto_time 0",
        "global sysui_demo_allowed 1",
        "global window_animation_scale 0",
        "global transition_animation_scale 0",
        "global animator_duration_scale 0",
        "global stay_on_while_plugged_in 7",
        "secure disable_secure_windows 1",
        "secure immersive_mode_confirmations confirmed",
        "system accelerometer_rotation 0",
        "system time_12_24 24",
    ):
        device.shell(f"settings put {setting}")
    device.shell("setprop persist.sys.timezone Asia/Seoul && input keyevent KEYCODE_WAKEUP && wm dismiss-keyguard")
    device.run("install", "-r", str(apk))
    photos = read_photos()
    for folder in {photo.folder for photo in photos}:
        device.shell(f"mkdir -p /sdcard/{folder} && rm -f /sdcard/{folder}/IMG_*.jpg")
        device.run("push", *(str(PHOTOS / photo.name) for photo in photos if photo.folder == folder), f"/sdcard/{folder}/")
    (OUT / "fonts").mkdir(exist_ok=True)
    for font in ("Roboto-Regular.ttf", "NotoSansCJK-Regular.ttc"):
        device.run("pull", f"/system/fonts/{font}", str(OUT / "fonts"))
    device.shell("content call --uri content://media --method scan_volume --arg external_primary")


def media_ids(device: Device) -> dict[str, str]:
    rows = device.shell("content query --uri content://media/external/images/media --projection _id:_display_name")
    ids = {name: id_ for id_, name in re.findall(r"_id=(\d+), _display_name=(.+)", rows)}
    if set(ids) != {photo.name for photo in read_photos()}:
        raise SystemExit("기기에 목록과 다른 사진이 있다. 빈 에뮬레이터를 쓴다.")
    return ids


def fill(device: Device, language: Language) -> None:
    """앱을 처음 깐 것으로 되돌리고, 그 언어의 앨범과 즐겨찾기를 넣는다."""
    device.shell(f"pm clear {APP} && pm grant {APP} android.permission.READ_MEDIA_IMAGES")
    device.shell(f"cmd locale set-app-locales {APP} --locales {language.locale}")
    device.shell(f"date {NOW}")
    photos, ids = read_photos(), media_ids(device)
    device.shell(f"am start -W -n {ACTIVITY}")
    end = time.monotonic() + WAIT
    while device.shell(f"sqlite3 {DATABASE} 'select count(*) from photo_index' 2>/dev/null || true").strip() != str(len(photos)):
        if time.monotonic() > end:
            raise SystemExit("색인이 끝나지 않는다.")
        time.sleep(0.5)
    device.shell(f"am force-stop {APP}")
    added = 1_790_000_000_000
    rows = [f"insert into favorites values ({ids[photo.name]}, {added});" for photo in photos if photo.favorite]
    for number, (key, name) in enumerate(WORDS[language.key]["albums"].items(), 1):
        rows.append(f"insert into albums values ({number}, '{name}', null, {added - number});")
        members = [photo for photo in photos if key in photo.albums]
        rows += [f"insert into album_members values ({number}, {ids[photo.name]}, {added - nth});" for nth, photo in enumerate(members)]
    owner = device.shell(f"stat -c %U {DATABASE}").strip()
    device.shell(f'su {owner} sqlite3 {DATABASE} "{" ".join(rows)}"')


def clean_status_bar(device: Device) -> None:
    for command in (
        "enter",
        "clock -e hhmm 1000",
        "battery -e level 100 -e plugged false",
        "network -e wifi show -e level 4 -e fully true",
        "network -e mobile hide",
        "notifications -e visible false",
    ):
        device.shell(f"am broadcast -a com.android.systemui.demo -e command {command}")


def shoot(device: Device, shown: Shown, scene: Scene) -> Path:
    device.shell(f"am force-stop {APP} && date {NOW}")
    device.shell(f"wm size {scene.size[0]}x{scene.size[1]} && wm density {DENSITY} && cmd uimode night {'yes' if scene.dark else 'no'}")
    clean_status_bar(device)
    device.shell(f"am start -W -n {ACTIVITY}")
    device.photo(0)
    scene.steps(device, shown)
    picture = device.picture()
    if picture.size != scene.size:
        raise SystemExit(f"{scene.name} 의 크기가 {picture.size} 이다.")
    path = OUT / ("pictures-with-ads" if shown.ads else "pictures") / shown.language.key / f"{scene.name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    picture.save(path)
    return path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="이 일에만 쓰는 에뮬레이터")
    parser.add_argument("--apk", type=Path, default=APK)
    parser.add_argument("--languages", nargs="+", choices=[language.key for language in LANGUAGES], default=[it.key for it in LANGUAGES])
    parser.add_argument("--scenes", nargs="+", choices=[scene.name for scene in SCENES], default=[scene.name for scene in SCENES])
    parser.add_argument("--prepared", action="store_true", help="앱과 사진을 이미 넣었다")
    parser.add_argument("--ads", action="store_true", help="-Pads=test 로 만든 앱이다. pictures-with-ads 에 둔다")
    asked = parser.parse_args()
    device = Device(asked.serial)
    if not asked.prepared:
        prepare(device, asked.apk)
    for language in LANGUAGES:
        if language.key not in asked.languages:
            continue
        fill(device, language)
        for scene in SCENES:
            if scene.name in asked.scenes:
                print(shoot(device, Shown(language, asked.ads), scene).relative_to(REPO), flush=True)


if __name__ == "__main__":
    main()
