#!/bin/bash
# 바뀐 파일의 이름을 한 줄에 하나씩 받아 검사할 플랫폼을 적는다.
# 어느 쪽인지 모르는 파일이 있거나 바뀐 파일이 없으면 둘 다 검사한다.
set -euo pipefail

android=false
ios=false
seen=false
while IFS= read -r file || [[ -n "$file" ]]; do
    seen=true
    case "$file" in
        ios/*) ios=true ;;
        app/* | benchmark/* | konsist/* | gradle/* | gradlew | gradlew.bat | *.gradle.kts | gradle.properties | detekt.yml | lint.xml | .editorconfig)
            android=true
            ;;
        docs/* | AGENTS.md | CONTEXT.md | DESIGN.md) ;;
        *)
            android=true
            ios=true
            ;;
    esac
done
if ! $seen; then
    android=true
    ios=true
fi
echo "android=$android"
echo "ios=$ios"
