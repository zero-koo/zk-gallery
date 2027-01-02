# /// script
# requires-python = ">=3.11"
# dependencies = ["numpy==2.3.3", "pillow==11.3.0", "resvg-py==0.2.3"]
# ///
"""앱 아이콘과 대표 그림을 그린다. 대표 그림은 오너가 고르도록 두 안이 있다."""

import argparse
import io
import re
import xml.etree.ElementTree as ET

import numpy as np
import resvg_py
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

from common import LANGUAGES, OUT, PHOTOS, RES, Language, string

ANDROID = "{http://schemas.android.com/apk/res/android}"
AAPT = "{http://schemas.android.com/aapt}"
ICON = 512
# 108dp 가운데 72dp 만 보인다.
LAYER, VISIBLE = 108, 72

# 두 배로 그려 줄인다.
SCALE = 2
WIDTH, HEIGHT = 1024, 500
INK, MUTED = "#0B1322", "#515C70"
NOTO = {"ja": 0, "ko": 1, "zh": 3}
LUMA = np.array([0.2126, 0.7152, 0.0722])


def color(value: str) -> tuple[str, float]:
    digits = value.lstrip("#")
    return (f"#{digits[2:]}", int(digits[:2], 16) / 255) if len(digits) == 8 else (f"#{digits}", 1.0)


def svg_of(drawable: str) -> str:
    """벡터 그림을 SVG 로 옮긴다. 아이콘이 쓰는 것만 안다."""
    root = ET.parse(RES / "drawable" / f"{drawable}.xml").getroot()
    side = float(root.get(f"{ANDROID}viewportWidth"))
    defs, shapes = [], []

    def paint(path: ET.Element, name: str) -> str:
        where = name.removesuffix("Color")
        plain = path.get(f"{ANDROID}{name}")
        if plain:
            shade, opacity = color(plain)
            return f'{where}="{shade}" {where}-opacity="{opacity}"'
        holder = path.find(f"{AAPT}attr[@name='android:{name}']")
        if holder is None:
            return f'{where}="none"'
        gradient = holder[0]

        def get(key: str) -> str | None:
            return gradient.get(f"{ANDROID}{key}")

        stops = [(item.get(f"{ANDROID}offset"), item.get(f"{ANDROID}color")) for item in gradient] or [
            ("0", get("startColor")),
            ("1", get("endColor")),
        ]
        inside = "".join(f'<stop offset="{at}" stop-color="{color(c)[0]}" stop-opacity="{color(c)[1]}"/>' for at, c in stops)
        key = f"g{len(defs)}"
        if get("type") == "radial":
            place = f'cx="{get("centerX")}" cy="{get("centerY")}" r="{get("gradientRadius")}"'
            defs.append(f'<radialGradient id="{key}" gradientUnits="userSpaceOnUse" {place}>{inside}</radialGradient>')
        else:
            place = f'x1="{get("startX")}" y1="{get("startY")}" x2="{get("endX")}" y2="{get("endY")}"'
            defs.append(f'<linearGradient id="{key}" gradientUnits="userSpaceOnUse" {place}>{inside}</linearGradient>')
        return f'{where}="url(#{key})"'

    def walk(parent: ET.Element) -> None:
        for child in parent:
            if child.tag == "group":
                shapes.append(f'<g transform="translate({child.get(f"{ANDROID}translateX")} {child.get(f"{ANDROID}translateY")})">')
                walk(child)
                shapes.append("</g>")
            elif child.tag != "path":
                raise SystemExit(f"아이콘에 모르는 것이 있다: {child.tag}")
            else:
                rule = "evenodd" if child.get(f"{ANDROID}fillType") == "evenOdd" else "nonzero"
                fill, stroke = paint(child, "fillColor"), paint(child, "strokeColor")
                width = child.get(f"{ANDROID}strokeWidth", "0")
                data = child.get(f"{ANDROID}pathData")
                shapes.append(f'<path d="{data}" fill-rule="{rule}" {fill} {stroke} stroke-width="{width}"/>')

    walk(root)
    edge = side * (LAYER - VISIBLE) / 2 / LAYER
    box = f"{edge} {edge} {side - 2 * edge} {side - 2 * edge}"
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box}"><defs>{"".join(defs)}</defs>{"".join(shapes)}</svg>'


def icon(side: int) -> Image.Image:
    layers = [
        Image.open(io.BytesIO(bytes(resvg_py.svg_to_bytes(svg_string=svg_of(name), width=side, height=side)))).convert("RGBA")
        for name in ("ic_launcher_background", "ic_launcher_foreground")
    ]
    return Image.alpha_composite(*layers)


def px(value: float) -> int:
    return round(value * SCALE)


def rounded(size: tuple[int, int], radius: float, corners: tuple[bool, ...] = (True,) * 4) -> Image.Image:
    mask = Image.new("L", size)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, 255, corners=corners)
    return mask


def photo(name: str, size: tuple[int, int], center: tuple[float, float] = (0.5, 0.5)) -> Image.Image:
    return ImageOps.fit(Image.open(PHOTOS / f"IMG_{name}.jpg").convert("RGB"), size, Image.LANCZOS, centering=center)


def glass(
    canvas: Image.Image,
    box: tuple[int, int, int, int],
    radius: float,
    *,
    bezel: float,
    refraction: float,
    blur: float,
    tint: float,
    brightness: tuple[float, float],
    glow: float = 0.32,
) -> None:
    """앱의 유리(`GlassShader.kt`)와 같은 셈으로 [canvas] 위에 볼록한 유리를 놓는다."""
    left, top, right, bottom = box
    width, height = right - left, bottom - top
    shadow = Image.new("L", canvas.size)
    ImageDraw.Draw(shadow).rounded_rectangle((left, top + px(8), right, bottom + px(8)), radius, 64)
    canvas.paste(Image.new("RGB", canvas.size, INK), mask=shadow.filter(ImageFilter.GaussianBlur(px(14))))

    behind = np.asarray(canvas.filter(ImageFilter.GaussianBlur(blur)) if blur else canvas, dtype=np.float32) / 255
    y, x = np.mgrid[0:height, 0:width].astype(np.float32) + 0.5
    cx, cy = x - width / 2, y - height / 2
    qx, qy = np.abs(cx) - (width / 2 - radius), np.abs(cy) - (height / 2 - radius)
    kx, ky = np.maximum(qx, 0), np.maximum(qy, 0)
    away = np.hypot(kx, ky)
    depth = radius - away - np.minimum(np.maximum(qx, qy), 0)
    safe = np.maximum(away, 1e-6)
    nx = np.where(away > 0, kx / safe, qx > qy) * np.sign(cx)
    ny = np.where(away > 0, ky / safe, qx <= qy) * np.sign(cy)
    slope = np.clip(1 - depth / bezel, 0, 1)
    bend = (1 - np.sqrt(1 - slope**2)) * refraction
    sx = np.clip(left + x - nx * bend, 0, canvas.width - 1).astype(int)
    sy = np.clip(top + y - ny * bend, 0, canvas.height - 1).astype(int)
    rgb = behind[sy, sx]
    rgb = rgb * np.minimum(1, brightness[1] / np.maximum(np.sqrt(rgb**2 @ LUMA), 0.001))[..., None]
    rgb = np.minimum(rgb + np.maximum(brightness[0] - rgb @ LUMA, 0)[..., None], 1)
    rgb = rgb + (1 - rgb) * tint
    edge = np.clip(1 - depth / px(8), 0, 1)
    rgb = rgb + (1 - rgb) * (glow * edge**2)[..., None]
    pane = Image.fromarray((rgb * 255).round().astype(np.uint8))

    lit = np.clip(np.abs(nx + ny) / np.sqrt(2), 0, 1) ** 2 * np.clip(1 - np.abs(depth - px(0.8)) / px(0.9), 0, 1)
    pane.paste(Image.new("RGB", pane.size, "white"), mask=Image.fromarray((lit * 230).astype(np.uint8)))
    canvas.paste(pane, (left, top), rounded((width, height), radius))


def font(language: Language, size: float, weight: int, latin: bool = False) -> ImageFont.FreeTypeFont:
    """안드로이드가 그 언어에 쓰는 글꼴. shoot.py 가 에뮬레이터에서 가져온다."""
    fonts = OUT / "fonts"
    if latin or language.key not in NOTO:
        face = ImageFont.truetype(fonts / "Roboto-Regular.ttf", px(size))
        face.set_variation_by_axes([weight, 100, 0])
    else:
        face = ImageFont.truetype(fonts / "NotoSansCJK-Regular.ttc", px(size), index=NOTO[language.key])
        face.set_variation_by_axes([weight])
    return face


def lines_within(text: str, face: ImageFont.FreeTypeFont, width: float) -> list[str]:
    """[width] 에 들어가게 나눈 글. 줄의 길이가 서로 비슷하게 끊는다."""
    if face.getlength(text) <= px(width):
        return [text]
    # 빈칸이 없는 일본어는 조사 뒤에서 끊는다.
    cuts = [match.start() for match in re.finditer(r" |(?<=[がにをは])", text)]
    best = min(cuts, key=lambda at: max(face.getlength(text[:at]), face.getlength(text[at:].strip())))
    return [text[:best], text[best:].strip()]


def write(
    canvas: Image.Image, language: Language, at: tuple[float, float], width: float, *, anchor: str, name_size: float, line_size: float
) -> None:
    """앱의 이름과, 앱의 개인정보 안내에 있는 약속 한 줄. [at] 의 y 는 묶음의 가운데다."""
    draw = ImageDraw.Draw(canvas)
    promise = font(language, line_size, 500)
    lines = lines_within(string(language, "privacy_promise"), promise, width)
    if any(promise.getlength(line) > px(width) for line in lines):
        raise SystemExit(f"{language.key} 의 글이 두 줄에 들어가지 않는다.")
    step = line_size * 1.42
    under = name_size * 1.15 + line_size * 0.55
    top = at[1] - (under + step * len(lines)) / 2
    draw.text((px(at[0]), px(top + name_size * 0.95)), "zk-gallery", INK, font(language, name_size, 800, latin=True), anchor=f"{anchor}s")
    for number, line in enumerate(lines):
        draw.text((px(at[0]), px(top + under + step * (number + 0.75))), line, MUTED, promise, anchor=f"{anchor}s")


def four_photos(language: Language) -> Image.Image:
    """가안. 앱 아이콘의 사진 넉 장과 물방울을 진짜 사진으로 놓는다."""
    fade = np.linspace([255, 255, 255], [0xDC, 0xE7, 0xFF], px(HEIGHT))
    canvas = Image.fromarray(np.repeat(fade[:, None], px(WIDTH), 1).round().astype(np.uint8))
    side, gap, left, top = 190, 8, 548, 56
    tiles = [
        ("20261025_165823", (0.5, 0.5)),
        ("20260930_174434", (0.5, 0.6)),
        ("20261031_173916", (0.5, 0.9)),
        ("20260929_171943", (0.5, 0.5)),
    ]
    for number, (name, center) in enumerate(tiles):
        corners = tuple(number == corner for corner in (0, 1, 3, 2))
        place = (px(left + number % 2 * (side + gap)), px(top + number // 2 * (side + gap)))
        canvas.paste(photo(name, (px(side), px(side)), center), place, rounded((px(side), px(side)), px(84), corners))
    middle, radius = (left + side + gap / 2, top + side + gap / 2), 104
    box = tuple(px(value) for value in (middle[0] - radius, middle[1] - radius, middle[0] + radius, middle[1] + radius))
    glass(canvas, box, px(radius), bezel=px(62), refraction=px(64), blur=0, tint=0.12, brightness=(0, 1))
    write(canvas, language, (84, HEIGHT / 2), 420, anchor="l", name_size=78, line_size=30)
    return canvas


def glass_over_grid(language: Language) -> Image.Image:
    """나안. 사진이 가득한 격자 위에 앱의 유리를 띄운다."""
    canvas = Image.new("RGB", (px(WIDTH), px(HEIGHT)), "#F2F5F9")
    names = (
        "20261025_172419 20261030_162230 20261028_153739 20261031_165250 20261030_144306 20260412_174518 "
        "20261031_143759 20261028_144408 20261030_171007 20260930_174434 20261027_163518 20261024_172119 "
        "20261030_154224 20261020_171930 20261025_153316 20261031_173916 20261025_165823 20261007_172257"
    ).split()
    columns, gap = 6, 3
    side = (WIDTH - gap * (columns - 1)) / columns
    top = (HEIGHT - side * 3 - gap * 2) / 2
    for number, name in enumerate(names):
        place = (px(number % columns * (side + gap)), px(top + number // columns * (side + gap)))
        canvas.paste(photo(name, (px(side) + 1, px(side) + 1)), place)
    half, tall = 330, 120
    box = tuple(px(value) for value in (WIDTH / 2 - half, HEIGHT / 2 - tall, WIDTH / 2 + half, HEIGHT / 2 + tall))
    glass(canvas, box, px(84), bezel=px(44), refraction=px(72), blur=px(13), tint=0.66, brightness=(0.5, 1))
    write(canvas, language, (WIDTH / 2, HEIGHT / 2), 560, anchor="m", name_size=80, line_size=30)
    return canvas


FEATURES = {"a": four_photos, "b": glass_over_grid}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--languages", nargs="+", choices=[it.key for it in LANGUAGES], default=[it.key for it in LANGUAGES])
    asked = parser.parse_args()
    pictures = OUT / "pictures"
    pictures.mkdir(parents=True, exist_ok=True)
    icon(ICON).save(pictures / "icon.png", optimize=True)
    for language in LANGUAGES:
        if language.key not in asked.languages:
            continue
        (pictures / language.key).mkdir(exist_ok=True)
        for key, draw in FEATURES.items():
            picture = draw(language).resize((WIDTH, HEIGHT), Image.LANCZOS)
            picture.save(pictures / language.key / f"feature-{key}.png", optimize=True)


if __name__ == "__main__":
    main()
