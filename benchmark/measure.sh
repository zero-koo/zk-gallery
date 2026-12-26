#!/bin/bash
# 성능 기준(docs/specs/v1.md 의 G1~G10)을 잰다. 하나씩 따로 부를 수 있다.
#
#   ANDROID_SERIAL=emulator-5554 benchmark/measure.sh all
#
#   install          잴 앱과 재는 앱을 만들어 넣는다. 쓰던 zk-gallery 와 이름이 달라 그 자료를 건드리지 않는다.
#   photos <장수>    1200만 화소 사진을 그 장수가 될 때까지 더한다.
#   rows <장수>      줄의 수만 채우는 작은 사진을 더한다.
#   day <장수>       오늘 하루에 몰린 작은 사진을 더한다.
#   run <이름>...    start index grid grid-again grid-places calendar viewer viewer-open memory memory-strip sync sync-places places glass no-glass 가운데 고른 것을 잰다.
#   map              지도를 키우고 줄이고 민다. 앱에서 지도의 「시작」을 먼저 눌러 둔다. 인터넷과 키가 있어야 한다.
#   unfolded, folded 에뮬레이터의 화면을 펼친 폴드의 크기로 바꾸거나 되돌린다. 폴드에서는 손으로 펴고 접는다.
#   size             G9
#   build-time [번]  G10
#   report           모은 수치를 표로 보인다.
#   clean            만든 사진과 두 앱을 지운다. 기기에 있던 사진은 그대로다.
#
# 결과는 RESULTS(처음 값은 benchmark/results)에 쌓인다. build 안에 두면 G10 을 재다 지워진다. 다른 Gradle 이나 에뮬레이터가 돌면 재지 않는다.
set -euo pipefail
cd "$(dirname "$0")/.."

APP=com.zerokoo.gallery.benchmark
RUNNER=com.zerokoo.gallery.measure
FOLDER=/sdcard/Pictures/zk-gallery-benchmark
OUT=/sdcard/Android/media/$RUNNER
RESULTS=${RESULTS:-benchmark/results}
KB_PER_PHOTO=600
mkdir -p "$RESULTS"

die() { echo "$*" >&2; exit 1; }
device() { : "${ANDROID_SERIAL:?잴 기기를 ANDROID_SERIAL 로 고른다}"; adb -s "$ANDROID_SERIAL" "$@"; }
sh_() { device shell "$@" </dev/null | tr -d '\r'; }

busy() {
    pgrep -fl 'Gradle Test Executor|GradleWorkerMain|kotlin-compiler-embeddable.*-Xmx.*--worker' | cut -c1-120 || true
    ./gradlew --status | grep BUSY || true
    adb devices | awk -v mine="${ANDROID_SERIAL:-}" '/^emulator-/ && $1 != mine { print "다른 에뮬레이터 " $1 }'
}

busiest() { ps -Aro pcpu=,comm= | sed -n "1,4p"; }

# 시험 삼아 돌릴 때만 BUSY_OK=1 을 준다. 그때의 수치는 쓰지 않는다.
need_quiet() {
    [ -z "${BUSY_OK:-}" ] || return 0
    for _ in 1 2 3 4 5 6; do [ -z "$(busy)" ] && return; sleep 5; done
    busy >&2
    die "다른 일이 돌고 있어 재지 않는다."
}

install() {
    ./gradlew -q :app:assembleBenchmark :benchmark:assembleBenchmark
    for apk in app/build/outputs/apk/benchmark/app-benchmark.apk benchmark/build/outputs/apk/benchmark/benchmark-benchmark.apk; do
        device install -r -g "$apk" >/dev/null
    done
}

instrument() {
    local log; log=$(sh_ am instrument -w -r "$@" $RUNNER/androidx.test.runner.AndroidJUnitRunner)
    grep -q '^OK (' <<<"$log" || die "$log"
}

make() {
    local kind=$1 total=$2 kb=$3 free need
    free=$(sh_ df -k /data | awk 'NR == 2 { print $4 }')
    need=$(( (total - $(sh_ "ls $FOLDER/*/$kind-* 2>/dev/null | wc -l")) * kb ))
    [ "$free" -gt $(( need + 1024 * 1024 )) ] || die "기기의 저장 공간이 모자란다: $((free / 1024))MB 남음, $((need / 1024))MB 필요"
    instrument -e class $RUNNER.MakePhotos -e "${kind}s" "$total"
}

# 기기가 만들어 둔 미리보기 가운데 우리 사진의 것만 지운다.
forget_thumbnails() {
    sh_ "content query --uri content://media/external/images/media --projection _id --where \"relative_path like 'Pictures/zk-gallery-benchmark/%'\" | sed -n 's|.*_id=\([0-9]*\).*|/sdcard/Pictures/.thumbnails/\1.jpg|p' | xargs rm -f"
}

photo_count() { sh_ "content query --uri content://media/external/images/media --projection _id | grep -c _id" || true; }

# 결과를 담을 폴더를 만들고 재기 전의 상태를 적는다.
new_result() {
    local photos at
    photos=$(photo_count)
    at="$RESULTS/$(date +%m%d-%H%M%S)-$1-$photos-$(sh_ wm size | awk 'END { print $NF }')"
    mkdir -p "$at"
    { date; uptime; echo "photos=$photos"; sh_ getprop ro.product.model; sh_ getprop ro.build.fingerprint; git rev-parse HEAD; busiest; } > "$at/state.txt"
    echo "$at"
}

measure() {
    local name=$1 test
    case $name in
        start) test=StartBenchmark#coldStart ;;
        index) test=IndexBenchmark#firstIndex ;;
        sync-places) test=IndexBenchmark#syncWithPlaces ;;
        places) test=IndexBenchmark#readPlaces ;;
        sync) test=IndexBenchmark#syncAfterChange ;;
        grid) test=ScrollBenchmark#gridNeverSeen ;;
        grid-places) test=ScrollBenchmark#gridWhileReadingPlaces ;;
        grid-again) test=ScrollBenchmark#gridSeenBefore ;;
        calendar) test=ScrollBenchmark#calendarNeverSeen ;;
        viewer) test=ScrollBenchmark#viewer ;;
        viewer-open) test=ScrollBenchmark#viewerOpenAndClose ;;
        glass) test=ScrollBenchmark#gridWithGlass ;;
        no-glass) test=ScrollBenchmark#gridWithoutGlass ;;
        memory) test=ViewerMemory#peak ;;
        memory-strip) test=ViewerMemory#peakOverStrip ;;
        *) die "모르는 이름: $name" ;;
    esac
    need_quiet
    case $name in grid | grid-places | calendar | viewer | viewer-open | glass | no-glass) forget_thumbnails ;; esac
    local at; at=$(new_result "$name")
    sh_ rm -rf $OUT
    instrument -e class "$RUNNER.$test" -e androidx.benchmark.suppressErrors EMULATOR
    { uptime; busiest; busy; } >> "$at/state.txt"
    device pull $OUT/. "$at" >/dev/null
    echo "$at"
}

# 지도가 든 앱의 창이 화면에 나온 때를 SurfaceFlinger 에서 모아 손짓의 때와 견준다. 거기에는 마지막 128장만 남아 재는 내내 읽는다.
map() {
    local kind at layer pid
    need_quiet
    sh_ am force-stop $APP
    sh_ am start -W -n $APP/com.zerokoo.gallery.app.MainActivity >/dev/null
    sleep 3
    instrument -e class "$RUNNER.MapGestures#open"
    layer=$(sh_ dumpsys SurfaceFlinger --list | sed -n "s/^RequestedLayerState{\(VRI-$APP[^ ]*\) .*/\1/p" | tail -1)
    [ -n "$layer" ] || die "지도가 든 창의 층을 찾지 못했다."
    trap 'sh_ am force-stop $RUNNER' EXIT  # 도중에 멈추면 기기에 남은 손짓도 멈춘다
    for kind in zoom pan; do
        at=$(new_result "map-$kind")
        sh_ rm -rf $OUT
        sh_ am instrument -w -r -e class "$RUNNER.MapGestures#$kind" $RUNNER/androidx.test.runner.AndroidJUnitRunner > "$at/run.txt" &
        pid=$!
        while kill -0 $pid 2>/dev/null; do sh_ "dumpsys SurfaceFlinger --latency '$layer'" >> "$at/latency.txt"; sleep 0.25; done
        grep -q '^OK (' "$at/run.txt" || die "$(cat "$at/run.txt")"
        { uptime; busiest; busy; } >> "$at/state.txt"
        device pull $OUT/. "$at" >/dev/null
        echo "$at"
    done
}

# 화면 그림을 찍는 크기(w880dp-h960dp-420dpi)와 같다.
unfolded() { [[ $ANDROID_SERIAL == emulator-* ]] || die "실제 기기는 손으로 편다."; sh_ wm size 2310x2520; }
folded() { [[ $ANDROID_SERIAL == emulator-* ]] || die "실제 기기는 손으로 접는다."; sh_ wm size reset; }

build_time() {
    need_quiet
    rm -f "$RESULTS/build-time.txt"
    for i in $(seq "${1:-5}"); do
        /usr/bin/time -p ./gradlew -q --no-build-cache clean assembleDebug 2>&1 | awk '/^real/ { print $2 }' | tee -a "$RESULTS/build-time.txt"
    done
}

clean() {
    for app in $APP $RUNNER; do device uninstall $app >/dev/null || true; done
    sh_ rm -rf $FOLDER
    # 루트 셸로 지우면 MediaStore 에 줄이 남는다. 많으면 한 번에 다 지워지지 않는다.
    local ours="--uri content://media/external/images/media --where \"relative_path like 'Pictures/zk-gallery-benchmark/%'\""
    for _ in 1 2 3 4 5 6 7 8 9 10; do
        [[ $(sh_ "content query $ours --projection _id") != *"No result found"* ]] || return 0
        sh_ "content delete $ours" >/dev/null || true
    done
    die "MediaStore 에 시험 사진의 줄이 남았거나 물어볼 수 없다."
}

size() { ./gradlew -q :app:assembleRelease; stat -f %z app/build/outputs/apk/release/app-release-unsigned.apk | tee "$RESULTS/size.txt"; }
report() { python3 benchmark/report.py "$RESULTS"; }

case ${1:-} in
    install) install ;;
    photos) make photo "$2" $KB_PER_PHOTO ;;
    rows) make row "$2" 8 ;;
    day) make day "$2" 8 ;;
    run) shift; for name; do measure "$name"; done ;;
    map) map ;;
    unfolded) unfolded ;;
    folded) folded ;;
    size) size ;;
    build-time) build_time "${2:-5}" ;;
    report) report ;;
    clean) clean ;;
    all)
        install
        make photo 5000 $KB_PER_PHOTO; measure index
        make photo 20000 $KB_PER_PHOTO
        measure index
        for name in start grid grid-again calendar viewer memory; do measure $name; done
        if [[ $ANDROID_SERIAL == emulator-* ]]; then
            unfolded
            for name in start grid grid-again calendar viewer memory; do measure $name; done
            folded
        fi
        make row 30000 8; measure sync
        clean
        size; build_time; report
        ;;
    *) sed -n '2,21p' "$0"; exit 1 ;;
esac
