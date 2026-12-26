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
first=(AlbumTests CalendarTests GridTests MapTests SettingsTests)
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
run build-for-testing -quiet

# 두 조각을 합치면 모든 테스트가 한 번씩인지 본다. 한쪽에서만 보면 된다.
if [ "$shard" = 1 ]; then
    names() {
        run test-without-building "${@:2}" -enumerate-tests -test-enumeration-style flat -test-enumeration-format json \
            -test-enumeration-output-path "build/tests-$1.json" >/dev/null
        jq -r '.values[].enabledTests[].identifier' "build/tests-$1.json" | sort
    }
    rm -f build/tests-*.json
    names all >build/tests-all.txt
    { names 0 $(shard_options 0) && names 1 $(shard_options 1); } | sort >build/tests-shards.txt
    [ -s build/tests-all.txt ] && diff build/tests-all.txt build/tests-shards.txt || {
        echo '두 조각을 합친 것이 모든 테스트와 다르다.' | say
        exit 1
    }
    echo "두 조각에 테스트 $(wc -l <build/tests-all.txt | tr -d ' ')개가 한 번씩 들어 있다."
fi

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
