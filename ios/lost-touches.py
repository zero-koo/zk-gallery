#!/usr/bin/env python3
"""lost-touches.py <xcresult>: 실패한 테스트가 모두 시뮬레이터가 누름을 잃어서인지 가린다.

모두 그렇다면 한 줄에 하나씩 테스트와 흔적을 탭으로 나눠 내고 0 으로 끝난다.
하나라도 아니면 까닭을 오류 출력에 적고 1 로 끝난다.

XCTest 는 손짓마다 가짜 손가락 장치를 새로 붙인다. 시뮬레이터의 backboardd 가 그 장치를 두 번 등록할 때가
있고, 그러면 누름은 한쪽에, 떼기는 다른 쪽에 들어가 앱에는 취소된 누름이 간다. 앱의 버그를 이것으로 잘못 보지
않게 조건을 좁혔다. 조건과 까닭은 docs/adr/0030 에 있다.
"""
import json
import pathlib
import subprocess
import sys
import tempfile
from datetime import datetime

ATTACHED = "digitizer attached"
# 누름을 잃으면 이 차례로 적힌다.
MARKS = ("unknown digitizer", "didn't see a previous touch down", "canceling paths")


def output(*command):
    return subprocess.run(command, check=True, stdout=subprocess.PIPE, text=True).stdout


def xcresult(*arguments):
    return output("xcrun", "xcresulttool", *arguments)


def flat(activities):
    """차례대로 (시작한 때, 이름)."""
    for activity in activities:
        if "startTime" in activity:
            yield activity["startTime"], activity["title"]
        yield from flat(activity.get("childActivities", []))


def touch_log(archive, start, end):
    """[start] 부터 [end] 까지 backboardd 가 손가락에 대해 적은 (때, 글)."""
    lines = output(
        "/usr/bin/log", "show", "--archive", str(archive), "--style", "ndjson", "--info", "--debug",
        "--start", f"@{int(start)}", "--end", f"@{int(end) + 1}",
        "--predicate", 'process == "backboardd" AND category == "TouchEvents"')
    for event in map(json.loads, lines.splitlines()):
        if "eventMessage" not in event:
            continue
        at = datetime.strptime(event["timestamp"], "%Y-%m-%d %H:%M:%S.%f%z")
        if start <= at.timestamp() <= end:
            yield at, event["eventMessage"]


def marks_in_the_last_touch(log):
    """마지막 손짓에 셋이 차례로 있으면 그 (때, 글) 셋, 아니면 None."""
    last = []
    for at, message in log:
        if message.startswith(ATTACHED):
            last = []
        last.append((at, message))
    rest = iter(last)
    marks = [next(((at, mark) for at, message in rest if mark in message), None) for mark in MARKS]
    return marks if all(marks) else None


def trace(archive, activities):
    """누름을 잃은 흔적. 없으면 None. 실패한 뒤의 뒷정리는 보지 않는다. 거기서 한 손짓은 실패의 까닭이 아니다."""
    end = next((time for time, title in activities if title == "Tear Down"), None)
    if end is None:
        return None
    activities = [each for each in activities if each[0] < end]
    times = [time for time, _ in activities]
    marks = marks_in_the_last_touch(touch_log(archive, min(times), end))
    if marks is None:
        return None
    # 앱을 다시 켰다면 테스트가 이어 간 것이라, 실패한 까닭이 다른 데 있을 수 있다.
    lost = marks[-1][0].timestamp()
    if any(time > lost and title.startswith(("Open ", "Launch ", "Terminate ")) for time, title in activities):
        return None
    return ", ".join(f"{at:%H:%M:%S.%f%z} {mark}" for at, mark in marks)


def main(result):
    summary = json.loads(xcresult("get", "test-results", "summary", "--path", result))
    failures = summary["testFailures"]
    tests = {(each["targetName"], each["testIdentifierString"]) for each in failures}
    if not tests or not len(tests) == len(failures) == summary["failedTests"]:
        sys.exit("테스트마다 실패가 하나인 것이 아니다")
    for each in failures:
        # 프로세스가 죽은 것은 거의 다른 글로 남는다. 그렇지 않은 것은 아래에서 충돌 보고서로 가린다.
        text = each["failureText"]
        if not text.startswith("XCTAssert") and not (text.startswith("Failed to ") and "No matches found for" in text):
            sys.exit(f"단언이나 요소를 찾지 못한 실패가 아니다: {each['testIdentifierString']}")

    lines = []
    with tempfile.TemporaryDirectory() as folder:
        xcresult("export", "diagnostics", "--path", result, "--output-path", folder)
        folder = pathlib.Path(folder)
        if crashes := [report.name for report in folder.rglob("Gallery*.ips")]:
            sys.exit(f"앱이 죽었다: {', '.join(crashes)}")
        archives = list(folder.rglob("system.logarchive"))
        if len(archives) != 1:
            sys.exit(f"시스템 기록이 {len(archives)}개다")
        for target, test in sorted(tests):
            runs = json.loads(xcresult("get", "test-results", "activities", "--path", result, "--test-id", test))
            activities = [each for run in runs["testRuns"] for each in flat(run["activities"])]
            found = trace(archives[0], activities) if activities else None
            if found is None:
                sys.exit(f"누름을 잃은 흔적이 없다: {target}/{test}")
            lines.append(f"{target}/{test.removesuffix('()')}\t{found}")
    print("\n".join(lines))


main(sys.argv[1])
