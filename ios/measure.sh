#!/bin/bash
# iOS 의 켜기, 넘기기, 메모리를 시뮬레이터에서 잰다. 쓰는 법은 docs/specs/performance.md 의 iOS 에 있다.
# 이 스크립트가 만든 시뮬레이터만 쓴다. 사진 권한을 창 없이 주려고 그 시뮬레이터의 권한 기록을 고친다.
set -euo pipefail
cd "$(dirname "$0")/.."

name=zk-gallery-measure
app=com.zerokoo.gallery
build=build/ios-measure
results=build/ios-measure/results.txt

device() { xcrun simctl list devices available | sed -n "s/^ *$name (\([0-9A-F-]*\)).*/\1/p" | head -1; }
id=$(device)

# 깔자마자 끄면 다시 켰을 때 앱이 없기도 하다.
boot() {
    xcrun simctl bootstatus "$id" -b >/dev/null
    xcrun simctl install "$id" $build/Build/Products/Release-iphonesimulator/Gallery.app
}

launch() { xcrun simctl launch --console-pty --terminate-running-process "$id" $app "$@" | tr -d '\r' | grep '^MEASURED '; }

case "${1:-}" in
    install)
        [[ -n $id ]] || id=$(xcrun simctl create $name 'iPhone 17' com.apple.CoreSimulator.SimRuntime.iOS-26-5)
        xcodebuild build -quiet -project ios/Gallery.xcodeproj -scheme Gallery -configuration Release -derivedDataPath $build \
            -destination "id=$id" ARCHS=arm64 SWIFT_ACTIVE_COMPILATION_CONDITIONS=MEASURES
        boot
        xcrun simctl shutdown "$id"
        sqlite3 "$HOME/Library/Developer/CoreSimulator/Devices/$id/data/Library/TCC/TCC.db" \
            "INSERT OR REPLACE INTO access (service, client, client_type, auth_value, auth_reason, auth_version, flags)
             VALUES ('kTCCServicePhotos', '$app', 0, 2, 2, 2, 16)"
        boot
        ;;
    photos)
        # 한 번에 많이 넣으면 Photos.sqlite-wal 이 사진보다 커진다. 다시 켜면 줄어든다.
        count=${2:?몇 장인지 적는다} seeded=${3:-0}
        while ((seeded < count)); do
            batch=$((count - seeded < 4000 ? count - seeded : 4000))
            launch -seed $batch -seeded "$seeded"
            seeded=$((seeded + batch))
            xcrun simctl shutdown "$id"
            boot
        done
        ;;
    run)
        shift
        for ((round = 0; round < ${ROUNDS:-5}; round++)); do
            for what in "$@"; do
                IFS=: read -r screen speed <<<"$what"
                line=$(launch -measure "$screen" -speed "${speed:-0}")
                echo "${line#MEASURED } load=$(sysctl -n vm.loadavg | cut -d' ' -f2)" | tee -a $results
            done
        done
        ;;
    clean) [[ -z $id ]] || xcrun simctl delete "$id" ;;
    *)
        echo '쓰는 법: ios/measure.sh install | photos <장수> [이미 넣은 장수] | run <start | grid:<속도> | calendar:<속도> | viewer>... | clean' >&2
        exit 2
        ;;
esac
