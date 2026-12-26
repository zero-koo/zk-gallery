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


def shown_intervals(folder):
    """지도에서 손가락이 움직이는 동안 새 그림이 화면에 나온 간격(ms). 회마다 나눈다. 손을 뗄 때 걸친 간격도 넣고, 누른 뒤 첫 그림까지는 뺀다."""
    unset = 2**62  # 아직 나오지 않은 프레임은 int64 의 가장 큰 값이다
    frames = [line.split() for line in (folder / "latency.txt").read_text().splitlines()]
    shown = sorted({int(f[1]) for f in frames if len(f) == 3 and 0 < int(f[1]) < unset})
    rounds = {}
    for line in (folder / "gestures.csv").read_text().splitlines()[1:]:
        turn, start, moved = map(int, line.split(",")[:3])
        during = [at for at in shown if start <= at <= moved]
        after = [at for at in shown if at > moved][:1]
        if not during or not after:
            sys.exit(f"{folder.name}: 화면에 나온 기록이 없는 손짓이 있다. 다시 잰다.")
        during += after
        rounds.setdefault(turn, []).extend((b - a) / 1e6 for a, b in zip(during, during[1:]))
    return list(rounds.values())


def show(folder):
    name, photos, size = folder.name.split("-", 2)[2].rsplit("-", 2)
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

    if (folder / "latency.txt").exists():
        rounds = shown_intervals(folder)
        every = [v for each in rounds for v in each]
        for wanted in (50, 95, 99, 100):
            row("", "움직이는 동안 화면에 나온 간격 ms", f"P{wanted}", percentile(every, wanted), [percentile(each, wanted) for each in rounds], None)
        print(f"\n간격 {len(every)}번 가운데 한 장 넘게 걸린 것이 {sum(v > 17.5 for v in every)}번이다(초당 60장으로 셈).")

    for file in folder.rglob("memory.csv"):
        header, *lines = (line.split(",") for line in file.read_text().splitlines())
        rows = [dict(zip(header, map(int, line))) for line in lines]
        # v1.md 의 G8. 화면 다섯 장과 화면의 크기와 상관없는 40MB. 사진 띠에는 한도가 없다.
        width, height = map(int, size.split("x"))
        goal, rest_limit, drawn_limit = ("G8", 80, 5 * width * height * 4 / 1024 / 1024 + 40) if name == "memory" else ("", None, None)
        measures = [(goal, "그때의 Graphics 를 뺀 나머지 MB", lambda r: r["pssKb"] - r["graphicsKb"], rest_limit)]
        if any(r["graphicsKb"] for r in rows):
            if not all(r["windowKb"] for r in rows):
                sys.exit(f"{folder.name}: 창의 버퍼를 읽지 못한 되풀이가 있다. gfxinfo 의 모양이 바뀌었는지 본다.")
            measures.append((goal, "그때의 Graphics 에서 창의 버퍼를 뺀 것 MB", lambda r: r["graphicsKb"] - r["windowKb"], drawn_limit))
        measures += [("", "PSS 최고치 MB", lambda r: r["pssKb"], None), ("", "그때의 Graphics MB", lambda r: r["graphicsKb"], None)]
        measures += [("", "그때의 Native Heap MB", lambda r: r["nativeKb"], None), ("", "그때의 Java Heap MB", lambda r: r["javaKb"], None)]
        measures.append(("", "연 뒤 HWUI 가 센 GPU 메모리 MB", lambda r: r["hwuiKb"], None))
        for which, metric, of, limit in measures:
            each = [of(r) / 1024 for r in rows]
            row(which, metric, "maximum", max(each), each, limit)
            row("", metric, "median", statistics.median(each), each, None)
        at = [r["atMs"] for r in rows]
        row("", "그때(전체 화면을 누른 뒤 ms)", "maximum", max(at), at, None)
        if goal and not any(r["graphicsKb"] for r in rows):
            print("\nGraphics 를 알리지 않는 기기라 G8 의 Graphics 한도는 견주지 못했다.")


results = pathlib.Path(sys.argv[1])
for folder in sorted(results.glob("*-*-*")):
    if any(folder.rglob("*benchmarkData.json")) or any(folder.rglob("memory.csv")) or (folder / "gestures.csv").exists():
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
