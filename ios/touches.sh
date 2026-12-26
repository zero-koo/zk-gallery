#!/bin/bash
# touches.sh <시뮬레이터 id> : 손짓의 수, 장치가 두 번 등록된 수, 버려진 움직임, 취소된 누름
xcrun simctl spawn "$1" log show --last 90m --info --debug --style compact --predicate 'process == "backboardd" AND category == "TouchEvents" AND (eventMessage CONTAINS "unknown digitizer" OR eventMessage CONTAINS "digitizer attached" OR eventMessage CONTAINS "previous touch down" OR eventMessage CONTAINS "canceling paths")' > build/touches.txt
echo "gestures=$(grep -c 'digitizer attached' build/touches.txt) twice=$(grep -c 'unknown digitizer' build/touches.txt) skipped=$(grep -c 'previous touch down' build/touches.txt) canceled=$(grep -c 'canceling paths' build/touches.txt)"
grep -E 'unknown digitizer|canceling paths' build/touches.txt | cut -c1-110 || true
