#!/bin/bash
# test.sh <시뮬레이터의 id>: CI 에서 iOS 의 모든 테스트를 돌린다.
#
# 실패한 테스트가 모두 시뮬레이터가 누름을 잃어서인 때만 그 테스트를 한 번 더 돌리고, 검사의 요약에 남긴다.
# 다른 실패는 다시 돌리지 않는다. 가리는 법은 lost-touches.py, 까닭은 docs/adr/0030 에 있다.
set -euo pipefail

simulator=$1
lost=build/lost-touches.txt

run() {
    xcodebuild "$1" -project ios/Gallery.xcodeproj -scheme Gallery -destination "id=$simulator" \
        -derivedDataPath build/ios "${@:2}"
}

say() {
    tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
}

rm -f "$lost"
code=0
run test -resultBundlePath build/ios.xcresult || code=$?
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
