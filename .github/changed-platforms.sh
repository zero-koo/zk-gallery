#!/bin/bash
# 바뀐 파일의 이름을 한 줄에 하나씩 받아 검사할 플랫폼을 적는다. 어느 쪽인지 모르는 이름이나 빈 줄이 있으면 둘 다 검사한다.
set -euo pipefail

android=false
ios=false
while IFS= read -r file; do
    case "$file" in
        ios/*) ios=true ;;
        app/* | benchmark/* | e2e/* | konsist/* | gradle/* | gradlew | gradlew.bat | *.gradle.kts | gradle.properties | detekt.yml | lint.xml | .editorconfig)
            android=true
            ;;
        docs/* | AGENTS.md | CONTEXT.md | DESIGN.md) ;;
        *)
            android=true
            ios=true
            ;;
    esac
done
echo "android=$android"
echo "ios=$ios"
