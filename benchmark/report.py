#!/usr/bin/env python3
"""measure.sh 가 모은 결과를 표로 보인다. 되풀이마다의 값으로 흩어진 정도를 함께 적는다."""
import json
import pathlib
import statistics
import sys

# 결과의 이름이 이것으로 시작하면 (기준, 수치, 값을 고르는 법, 한도)
LIMITS = {
    "start": [("G1", "timeToInitialDisplayMs", "median", 1000), ("G1", "timeToFullDisplayMs", "median", 1000)],
    "grid": [("G2", "frameDurationCpuMs", "P50", 16.6), ("G2", "frameDurationCpuMs", "P95", 33)],
    "glass": [("G2", "frameDurationCpuMs", "P50", 16.6), ("G2", "frameDurationCpuMs", "P95", 33)],
    "calendar": [("G3", "frameDurationCpuMs", "P50", 16.6), ("G3", "frameDurationCpuMs", "P95", 33)],
    "viewer": [("G4", "frameDurationCpuMs", "P50", 16.6), ("G4", "frameDurationCpuMs", "P95", 33)],
    "sync": [("G7", "syncMaxMs", "maximum", 200)],
}


def percentile(values, wanted):
    values = sorted(values)
    at = (len(values) - 1) * wanted / 100
    low = int(at)
    high = min(low + 1, len(values) - 1)
    return values[low] + (values[high] - values[low]) * (at - low)


def row(goal, metric, how, value, runs, limit):
    verdict = "" if limit is None else ("통과" if value <= limit else "못 미침")
    bound = "" if limit is None else f"{limit:g}"
    print(f"| {goal} | {metric} {how} | {value:.1f} | {min(runs):.1f}~{max(runs):.1f} ({len(runs)}번) | {bound} | {verdict} |")


def show(folder):
    name, photos, _ = folder.name.split("-", 2)[2].rsplit("-", 2)
    state = (folder / "state.txt").read_text().splitlines()
    print(f"\n### {folder.name}\n\n" + " / ".join(line.strip() for line in state if "load" in line))
    print("\n| 기준 | 수치 | 값 | 되풀이마다 | 한도 | |\n|---|---|---|---|---|---|")
    limits = {(m, h): (g, l) for g, m, h, l in LIMITS.get(name.removesuffix("-again").removesuffix("-places"), [])}
    if name == "index":
        # 실제 기기에는 있던 사진도 섞여 장수가 딱 맞지 않는다.
        goal, limit = ("G5", 30_000) if int(photos) >= 20_000 else ("G6", 10_000)
        limits = {(m, "maximum"): (goal, limit) for m in ("firstIndexSumMs", "firstIndexSinceLaunchMs")}
    for file in folder.rglob("*benchmarkData.json"):
        for benchmark in json.loads(file.read_text())["benchmarks"]:
            lost = []
            for metric, data in sorted(benchmark["metrics"].items()):
                if metric == "traceLost":
                    lost = data["runs"]
                    continue
                hows = {"maximum"} if metric == "longestFrameMs" else {"median", *(h for m, h in limits if m == metric)}
                for how in sorted(hows):
                    goal, limit = limits.get((metric, how), ("", None))
                    row(goal, metric, how, data[how], data["runs"], limit)
            for metric, data in sorted(benchmark["sampledMetrics"].items()):
                for wanted in (50, 95, 99):
                    goal, limit = limits.get((metric, f"P{wanted}"), ("", None))
                    each = [percentile(run, wanted) for run in data["runs"] if run]
                    row(goal, metric, f"P{wanted}", percentile([v for run in data["runs"] for v in run], wanted), each, limit)
            if any(lost):
                print(f"\n기록을 잃은 추적이 {len(lost)}번 가운데 {sum(lost):.0f}번이다. 그 되풀이의 frame 수치에는 실제보다 긴 프레임이 섞인다.")

    for file in folder.rglob("memory.csv"):
        rows = [[int(v) for v in line.split(",")] for line in file.read_text().splitlines()[1:]]
        for column, metric in enumerate(("PSS 최고치 MB", "그때의 Graphics MB", "그때의 Native Heap MB", "그때의 Java Heap MB", "그때(전체 화면을 누른 뒤 ms)")):
            each = [r[column] / (1 if column == 4 else 1024) for r in rows]
            row("G8" if column == 0 else "", metric, "maximum", max(each), each, 80 if column == 0 else None)
        row("", "PSS 최고치 MB", "median", statistics.median(r[0] / 1024 for r in rows), [r[0] / 1024 for r in rows], None)


results = pathlib.Path(sys.argv[1])
for folder in sorted(results.glob("*-*-*")):
    if any(folder.rglob("*benchmarkData.json")) or any(folder.rglob("memory.csv")):
        show(folder)
size, build = results / "size.txt", results / "build-time.txt"
if size.exists() or build.exists():
    print("\n### 앱 크기와 빌드\n\n| 기준 | 수치 | 값 | 되풀이마다 | 한도 | |\n|---|---|---|---|---|---|")
if size.exists():
    megabytes = int(size.read_text()) / 1_000_000
    row("G9", "릴리스 APK MB", "", megabytes, [megabytes], 10)
if build.exists():
    seconds = [float(line) for line in build.read_text().split()]
    row("G10", "clean assembleDebug 초", "median", statistics.median(seconds), seconds, 180)
