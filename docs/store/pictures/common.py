"""스크립트들이 함께 쓰는 자리와 목록. 규격은 ../listing.md 의 「만들 그림」이다."""

import csv
import json
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path

HERE = Path(__file__).parent
REPO = HERE.parents[2]
OUT = REPO / "build/store"
PHOTOS = OUT / "photos"
RES = REPO / "app/src/main/res"

WORDS = json.loads((HERE / "words.json").read_text())


@dataclass(frozen=True)
class Language:
    key: str
    locale: str
    strings: str


LANGUAGES = [
    Language("ko", "ko-KR", "values-ko"),
    Language("en", "en-US", "values"),
    Language("ja", "ja-JP", "values-ja"),
    Language("zh", "zh-Hant-TW", "values-b+zh+Hant"),
    Language("es", "es-ES", "values-es"),
]


@dataclass(frozen=True)
class Photo:
    taken: datetime
    folder: str
    albums: list[str]
    favorite: bool
    page: str

    @property
    def name(self) -> str:
        return f"IMG_{self.taken:%Y%m%d_%H%M%S}.jpg"


def read_photos() -> list[Photo]:
    """격자에 놓이는 차례대로, 최근 것부터."""
    with open(HERE / "photos.csv", newline="") as file:
        rows = [
            Photo(datetime.fromisoformat(row["taken"]), row["folder"], row["albums"].split(), row["favorite"] == "yes", row["page"])
            for row in csv.DictReader(file)
        ]
    return sorted(rows, key=lambda photo: photo.taken, reverse=True)


def string(language: Language, name: str) -> str:
    """앱의 화면에 나오는 글."""
    text = ET.parse(RES / language.strings / "strings.xml").find(f"string[@name='{name}']").text
    return text.replace("\\'", "'").replace("\\n", "\n")
