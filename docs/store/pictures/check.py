# /// script
# requires-python = ">=3.11"
# dependencies = ["pillow==11.3.0"]
# ///
"""만든 그림과 대체 글이 listing.md 의 규격과 수를 지키는지 본다. --sheet 는 언어마다 모아 본 한 장을 만든다."""

import argparse
import struct
import zlib
from dataclasses import dataclass
from math import gcd
from pathlib import Path

from PIL import Image

from common import LANGUAGES, OUT, WORDS

PICTURES = OUT / "pictures"
ALT_LIMIT = 140
RGB, RGBA = 2, 6


@dataclass(frozen=True)
class Kind:
    sizes: dict[str, tuple[int, int]]
    color: int
    limit: int


KINDS = [
    Kind({f"feature-{key}": (1024, 500) for key in "ab"}, RGB, 15_000_000),
    Kind(
        {f"phone-{name}": (1080, 1920) for name in "1-photos 2-calendar 3-albums 4-select 5-viewer 6-privacy 7-dark".split()},
        RGB,
        8_000_000,
    ),
    Kind(
        {"fold-1-photos": (2448, 1836), "fold-2-closed": (1230, 1968), "fold-3-calendar": (1836, 1836), "fold-4-albums": (2448, 1836)},
        RGB,
        8_000_000,
    ),
]
ICON = Kind({"icon": (512, 512)}, RGBA, 1024 * 1024)


def chunks(data: bytes) -> dict[bytes, bytes]:
    """PNG 의 덩이. 그림 라이브러리는 투명이 있는지와 비트 수를 바꿔 읽을 수 있어 파일에서 바로 본다."""
    found, at = {}, 8
    while at < len(data):
        length, name = struct.unpack(">I4s", data[at : at + 8])
        body = data[at + 8 : at + 8 + length]
        if zlib.crc32(name + body) != struct.unpack(">I", data[at + 8 + length : at + 12 + length])[0]:
            raise ValueError(name)
        found[name] = body
        at += 12 + length
    return found


def problems_of(path: Path, kind: Kind) -> list[str]:
    if not path.exists():
        return [f"{path.relative_to(OUT)}: 없다"]
    data = path.read_bytes()
    try:
        found = chunks(data)
    except (ValueError, struct.error):
        return [f"{path.relative_to(OUT)}: 깨진 PNG 다"]
    width, height, bits, color = struct.unpack(">IIBB", found[b"IHDR"][:10])
    wanted = kind.sizes[path.stem]
    problems = []
    if (width, height) != wanted:
        problems.append(f"크기가 {width}x{height} 이다. {wanted[0]}x{wanted[1]} 이어야 한다")
    if (bits, color) != (8, kind.color) or b"tRNS" in found:
        problems.append(f"색이 {'32비트 투명' if kind.color == RGBA else '24비트'}이 아니다")
    if len(data) > kind.limit:
        problems.append(f"{len(data):,}바이트다. {kind.limit:,} 까지다")
    if {b"eXIf", b"tEXt", b"iTXt"} & found.keys():
        problems.append("그림 밖의 글이 들어 있다")
    shades = [high - low for low, high in Image.open(path).convert("RGB").getextrema()]
    if max(shades) < 100:
        problems.append("거의 한 가지 색이다. 캡처가 막혔을 수 있다")
    return [f"{path.relative_to(OUT)}: {problem}" for problem in problems]


def check() -> list[str]:
    problems = problems_of(PICTURES / "icon.png", ICON)
    # 아이콘은 모서리를 깎지 않은 정사각형이다.
    if not problems and Image.open(PICTURES / "icon.png").getchannel("A").getextrema() != (255, 255):
        problems.append("icon.png: 비치는 곳이 있다")
    names = {name for kind in KINDS for name in kind.sizes}
    for language in LANGUAGES:
        folder = PICTURES / language.key
        for kind in KINDS:
            for name in kind.sizes:
                problems += problems_of(folder / f"{name}.png", kind)
        problems += [f"{language.key}/{file.name}: 목록에 없는 그림이다" for file in folder.glob("*") if file.stem not in names]
        alts = WORDS[language.key]["alt"]
        if set(alts) != names | {"icon"}:
            problems.append(f"{language.key}: 대체 글이 그림과 맞지 않는다 {set(alts) ^ (names | {'icon'})}")
        problems += [f"{language.key}: {name} 의 대체 글이 {len(alt)}자다" for name, alt in alts.items() if not 0 < len(alt) <= ALT_LIMIT]
    return problems


def ratios() -> str:
    seen = []
    for name, (width, height) in KINDS[2].sizes.items():
        shared = gcd(width, height)
        seen.append(f"{name} {width // shared}:{height // shared}")
    return ", ".join(seen)


def sheet(language: str) -> Path:
    """휴대폰 일곱 장을 위에, 폴더블 넉 장을 아래에 같은 높이로 놓는다."""
    gap, rows = 24, []
    for kind, height in ((KINDS[1], 760), (KINDS[2], 700)):
        row = [Image.open(PICTURES / language / f"{name}.png") for name in kind.sizes]
        rows.append([picture.resize((round(picture.width * height / picture.height), height), Image.LANCZOS) for picture in row])
    width = max(sum(it.width + gap for it in row) for row in rows) + gap
    canvas = Image.new("RGB", (width, sum(row[0].height + gap for row in rows) + gap), "#8A93A3")
    top = gap
    for row in rows:
        left = gap
        for picture in row:
            canvas.paste(picture, (left, top))
            left += picture.width + gap
        top += row[0].height + gap
    path = OUT / f"sheet-{language}.png"
    canvas.save(path, optimize=True)
    return path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sheet", action="store_true")
    asked = parser.parse_args()
    problems = check()
    if problems:
        raise SystemExit("\n".join(problems))
    count = len(list(PICTURES.rglob("*.png")))
    print(f"그림 {count}장과 대체 글이 규격에 맞다. 폴더블의 비율은 {ratios()}")
    if asked.sheet:
        for language in LANGUAGES:
            print(sheet(language.key))


if __name__ == "__main__":
    main()
