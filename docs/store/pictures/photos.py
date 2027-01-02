# /// script
# requires-python = ">=3.11"
# dependencies = ["pillow==11.3.0"]
# ///
"""시험 사진을 위키미디어 공용에서 받아 찍은 때를 적는다. 목록은 photos.csv 이고, 지금도 CC0 인 것만 받는다."""

import io
import json
import os
import time
import urllib.error
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

from PIL import ExifTags, Image

from common import PHOTOS, Photo, read_photos

API = "https://commons.wikimedia.org/w/api.php"
WIDTH = 1280
LIMIT = 200_000_000
# 검토자가 2017-06-05 전에 올라왔는지(그래서 CC0 인지) 아직 보지 않은 사진에 붙는다.
NOT_REVIEWED = "Category:Images from Unsplash (review needed)"


def fetch(url: str, data: bytes | None = None) -> bytes:
    request = urllib.request.Request(url, data, {"User-Agent": "photo-picker/1.0"})
    for _ in range(8):
        try:
            return urllib.request.urlopen(request, timeout=30).read()
        except urllib.error.HTTPError as error:
            if error.code != 429:
                raise
            time.sleep(int(error.headers.get("retry-after") or 5))
    raise SystemExit(f"받는 곳이 계속 바쁘다: {url}")


def title_of(page: str) -> str:
    return urllib.parse.unquote(page.split("/wiki/")[1]).replace("_", " ")


def links(photos: list[Photo]) -> dict[str, str]:
    """사진마다 받을 주소. 라이선스가 CC0 이 아니거나 검토가 끝나지 않은 사진이 있으면 멈춘다."""
    found = {}
    for start in range(0, len(photos), 50):
        query = {
            "action": "query",
            "format": "json",
            "prop": "imageinfo|categories",
            "clcategories": NOT_REVIEWED,
            "iiprop": "url|extmetadata",
            "iiurlwidth": WIDTH,
            "iiextmetadatafilter": "LicenseShortName|Restrictions",
            "titles": "|".join(title_of(photo.page) for photo in photos[start : start + 50]),
        }
        for page in json.loads(fetch(API, urllib.parse.urlencode(query).encode()))["query"]["pages"].values():
            info = page["imageinfo"][0]
            facts = {key: value["value"] for key, value in info["extmetadata"].items()}
            if facts["LicenseShortName"] != "CC0" or facts.get("Restrictions") or "categories" in page:
                raise SystemExit(f"CC0 으로 쓸 수 없다: {page['title']} {facts}")
            found[page["title"]] = info["thumburl"]
    return found


def is_saved(photo: Photo) -> bool:
    """이름은 찍은 때일 뿐이라, 목록에서 받을 곳만 바꾼 사진은 다시 받아야 한다."""
    path = PHOTOS / photo.name
    return path.exists() and Image.open(path).getexif().get(ExifTags.Base.ImageDescription) == photo.page


def save(photo: Photo, url: str) -> None:
    picture = Image.open(io.BytesIO(fetch(url))).convert("RGB")
    exif = Image.Exif()
    exif[ExifTags.Base.ImageDescription] = photo.page
    taken = exif.get_ifd(ExifTags.IFD.Exif)
    taken[ExifTags.Base.DateTimeOriginal] = f"{photo.taken:%Y:%m:%d %H:%M:%S}"
    taken[ExifTags.Base.OffsetTimeOriginal] = "+09:00"
    part = PHOTOS / f"{photo.name}.part"
    picture.save(part, "JPEG", quality=92, exif=exif)
    os.utime(part, (photo.taken.timestamp(),) * 2)
    part.rename(PHOTOS / photo.name)


def main() -> None:
    PHOTOS.mkdir(parents=True, exist_ok=True)
    photos = read_photos()
    # 목록에서 뺀 사진이 찍히지 않게 한다.
    for extra in {file.name for file in PHOTOS.iterdir()} - {photo.name for photo in photos}:
        (PHOTOS / extra).unlink()
    urls = links(photos)
    missing = [photo for photo in photos if not is_saved(photo)]
    with ThreadPoolExecutor(3) as pool:
        list(pool.map(lambda photo: save(photo, urls[title_of(photo.page)]), missing))
    size = sum(file.stat().st_size for file in PHOTOS.iterdir())
    if size > LIMIT:
        raise SystemExit(f"사진이 {size / 1e6:.0f}MB 다.")
    print(f"사진 {len(photos)}장, {size / 1e6:.0f}MB. 모두 CC0 이고 검토가 끝났다.")


if __name__ == "__main__":
    main()
