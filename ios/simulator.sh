#!/bin/bash
# 테스트할 시뮬레이터의 id 를 낸다. 없으면 만든다. 무엇을 골랐는지는 오류 출력에 적는다.
#
# 막 켜진 CI 러너는 깔린 시뮬레이터를 1분 넘게 모를 때가 있다. xcodebuild 는 1분만 찾아보고
# 「Unable to find a device」로 끝나므로, 보일 때까지 여기서 묻는다.
# iOS 26.5 가 없는 러너에서는 있는 26 가운데 가장 새것을 쓰고, 검사에 경고를 남긴다.
set -euo pipefail

device='iPhone 17'
os='26.5'

runtimes() {
    { xcrun simctl list runtimes available --json || true; } |
        jq -r '.runtimes[]? | select(.platform == "iOS" and (.version | startswith("26."))) | "\(.version) \(.identifier)"' |
        sort -V
}

# Xcode 가 없는 것은 기다려도 낫지 않는다.
xcrun --find simctl >/dev/null

for _ in {1..36}; do
    found=$(runtimes)
    runtime=$(awk -v os="$os" '$1 == os || index($1, os ".") == 1 { print $2 }' <<<"$found" | tail -1)
    [ -n "$runtime" ] && break
    echo "iOS $os 시뮬레이터가 아직 보이지 않는다" >&2
    sleep 5
done

if [ -z "$runtime" ]; then
    runtime=$(tail -1 <<<"$found" | cut -d' ' -f2)
    if [ -z "$runtime" ]; then
        echo '쓸 수 있는 iOS 26 시뮬레이터가 없다' >&2
        xcrun simctl runtime list >&2
        exit 1
    fi
    echo "::warning::iOS $os 가 보이지 않아 $runtime 로 돌린다" >&2
fi

id=$(xcrun simctl list devices available --json |
    jq -r --arg runtime "$runtime" --arg device "$device" \
        'first(.devices[$runtime][]? | select(.name == $device) | .udid) // empty')
id=${id:-$(xcrun simctl create "$device" "$device" "$runtime")}
echo "$device, $runtime, $id, ${SECONDS}초 기다렸다" >&2
echo "$id"
