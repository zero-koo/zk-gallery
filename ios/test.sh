#!/bin/bash
# test.sh <시뮬레이터의 id> <조각 0|1>: CI 에서 iOS 의 테스트를 둘로 나눠 돌린다. 까닭은 docs/adr/0029 에 있다.
#
# 조각 0 은 `first` 의 것만, 조각 1 은 그것을 뺀 모두를 돌린다. 새 테스트는 적지 않아도 조각 1 에 들어간다.
#
# 실패한 테스트가 모두 시뮬레이터가 누름을 잃어서인 때만 그 테스트를 한 번 더 돌리고, 검사의 요약에 남긴다.
# 다른 실패는 다시 돌리지 않는다. 가리는 법은 lost-touches.py, 까닭은 docs/adr/0030 에 있다.
set -euo pipefail

simulator=$1
shard=$2
first=(AlbumTests CalendarTests GridTests MapTests SettingsTests SpanishTests)
# 작업의 한도(45분)에 잘리면 기록과 결과가 남지 않는다. 이 스크립트를 켠 지 35분이면 xcodebuild 를 멈춰 결과를 닫게 한다.
limit=${LIMIT:-2100}
lost=build/lost-touches.txt
cut=build/cut.txt

run() {
    xcodebuild "$1" -project ios/Gallery.xcodeproj -scheme Gallery -destination "id=$simulator" \
        -derivedDataPath build/ios "${@:2}"
}

say() {
    tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
}

# shard_options <조각>: xcodebuild 에 줄 것을 한 줄에 하나씩.
shard_options() {
    case $1 in
        0) printf -- '-only-testing:GalleryUITests/%s\n' "${first[@]}" ;;
        1) printf -- '-skip-testing:GalleryUITests/%s\n' "${first[@]}" ;;
        *) echo "모르는 조각: $1" >&2 && return 2 ;;
    esac
}

rm -f "$lost" "$cut"
options=($(shard_options "$shard"))
# 틀린 이름은 두 조각에서 함께 무시되어 빠지는 테스트는 없지만, 조각 1 로 쏠린다.
for name in "${first[@]}"; do
    grep -qrE "class $name\b.*XCTestCase" ios/GalleryUITests || {
        echo "\`first\` 의 $name 이 ios/GalleryUITests 에 없다." | say
        exit 1
    }
done
run build-for-testing -quiet

code=0
run test-without-building "${options[@]}" -resultBundlePath build/ios.xcresult &
tests=$!
(sleep "$((limit > SECONDS ? limit - SECONDS : 0))" && touch "$cut" && pkill -INT -P "$tests" xcodebuild) &
clock=$!
wait "$tests" || code=$?
if [ -f "$cut" ]; then
    echo "테스트가 $((limit / 60))분 안에 끝나지 않아 멈췄다." | say
    exit 1
fi
pkill -P "$clock" || true
[ "$code" = 0 ] && exit

found=$(ios/lost-touches.py build/ios.xcresult) || exit "$code"
echo "$found" >"$lost"

only=()
{
    echo '### 시뮬레이터가 누름을 잃어 다시 돌리는 테스트'
    while IFS=$'\t' read -r test trace; do echo "- \`$test\`: $trace"; done <"$lost"
    echo
} | say
while IFS=$'\t' read -r test _; do only+=("-only-testing:$test"); done <"$lost"

if run test-without-building "${only[@]}" -resultBundlePath build/ios-again.xcresult; then
    echo '다시 돌려 모두 통과했다.' | say
else
    echo '다시 돌려도 실패했다.' | say
    exit "$code"
fi
