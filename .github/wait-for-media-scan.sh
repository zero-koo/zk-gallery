#!/bin/sh
# 켜진 에뮬레이터의 첫 미디어 스캔이 끝날 때까지 기다린다. 스캔이 도는 동안 시험이 사진의 이름을 바꾸면
# 스캔이 그 줄을 MediaStore 에서 지운다.
#
# 끝난 스캔은 MediaProvider 가 파일에 남긴 기록으로 본다. 그래서 이미 끝났어도 안다. 안드로이드 11 은 같은
# 스캔을 이어서 한 번 더 하므로, 스캔을 하는 MediaService 가 멈춘 것까지 본다.
#
# 안드로이드 11 은 켜질 때 MediaUpgradeReceiver 가 스캔과 함께 internal.db 를 열다가 가끔 실패하고, 쓰기 잠금을 쥔
# 연결을 남긴다. 그러면 스캔은 SQLITE_BUSY 로 버려지거나 파일마다 잠금을 기다리며 몇 분을 돈다. 스캔이 어떻게
# 보이든 잠금은 그 프로세스가 끝나야 풀리니, 리시버가 실패한 기록만 본다. 끝내면 시스템이 저장소를 다시 붙이면서
# 첫 스캔을 다시 시킨다.
#
#   ANDROID_SERIAL=emulator-5554 .github/wait-for-media-scan.sh [한도, 초]
set -u
limit=${1:-300}
began=$(date +%s)

scans() { adb shell dumpsys activity provider com.android.providers.media.MediaProvider 2>&1 | tr -d '\r' | grep 'Scanned .* due to'; }
scanning() { adb shell dumpsys activity services 2>&1 | grep 'ServiceRecord{.*com.android.providers.media.MediaService'; }
scanned() { scans | grep 'Scanned external_primary due to REASON_MOUNTED'; }
lock_left() { adb shell logcat -d -s MediaUpgradeReceiver:E 2>&1 | grep 'Error during upgrade of media db internal.db'; }
restart_provider() { adb shell am force-stop "$(adb shell pm list packages providers.media.module | tr -d '\r' | sed 's/^package://')"; }

restarted=
until scanned && ! scanning; do
    if [ "$(($(date +%s) - began))" -ge "$limit" ]; then
        echo "::error::${limit}초 안에 첫 미디어 스캔이 끝나지 않았다. 아래는 기기의 상태, 끝난 스캔, 도는 서비스, MediaProvider 의 마지막 로그다."
        # 기기가 없으면 logcat 은 기기를 끝없이 기다린다.
        adb get-state || exit 1
        scans
        scanning
        adb logcat -d -s MediaUpgradeReceiver:V MediaProvider:V MediaService:V ModernMediaScanner:V | grep -v -e 'Failed to visit' -e ': [[:blank:]]at ' | tail -n 200
        exit 1
    fi
    if [ -z "$restarted" ] && lock_left; then
        echo "::warning::MediaUpgradeReceiver 가 internal.db 의 잠금을 남겼다. 잠금을 쥔 MediaProvider 를 끝내고 다시 기다린다."
        restart_provider
        restarted=1
    fi
    sleep 2
done
echo "첫 미디어 스캔이 끝났다($(($(date +%s) - began))초 기다림)."
