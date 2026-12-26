#!/bin/bash
# 앱의 코드가 인터넷을 쓰지 않는지 본다. 까닭과 예외는 docs/adr/0027 에 있다.
# 크게 열거나 공유하는 iCloud 사진을 받는 파일에서만 isNetworkAccessAllowed 를 쓸 수 있다.
set -uo pipefail
cd "$(dirname "$0")" || exit 2

banned=(
    'isNetworkAccessAllowed|networkAccessAllowed'
    'import +([a-z]+ +)?(Network|CFNetwork|WebKit|SafariServices)'
    '(NS)?URL(Session|Request|Connection|Download)[A-Za-z]*|resourceBytes'
    'NW[A-Z][A-Za-z]*|CF(HTTP|Stream|Socket|Host)[A-Za-z]*|WK[A-Z][A-Za-z]*|SFSafariViewController'
    'AsyncImage|getaddrinfo|CLGeocoder|MK(Reverse)?Geocod[A-Za-z]*|MKLocalSearch[A-Za-z]*'
    # 지도는 보는 것만 쓴다. 둘러보기, 장소, 길 찾기, 지금 있는 곳은 쓰지 않는다.
    'MK(LookAround|Directions|MapItemRequest|MapSnapshot|TileOverlay|LocalPointsOfInterest|UserLocation|UserTracking)[A-Za-z]*'
    'showsUserLocation|userTrackingMode|CL(LocationManager|LocationUpdate|Monitor|BackgroundActivity)[A-Za-z]*'
    # 주소를 받으면 인터넷에서도 읽는다. 기기의 파일은 FileManager 나 contentsOfFile 로 읽는다.
    '((NS(Mutable)?)?(Data|String|Array|Dictionary)|XMLParser|init)\(contentsOf|^ *contentsOf'
)
pattern=$(IFS='|'; echo "${banned[*]}")

# 테스트는 가짜로 이 값을 확인해야 하므로(docs/specs/ios-v1.md) 보지 않는다.
found=$(grep -rnwE "$pattern" . --include='*.swift' --include='*.[chm]' --include='*.mm' --exclude-dir=GalleryTests --exclude-dir=GalleryShareTests --exclude-dir=GalleryUITests)
(($? > 1)) && exit 2
found=$(grep -vE '^\./Gallery/Data/OpenedPhotos\.swift:[0-9]+: *options\.isNetworkAccessAllowed = ' <<< "$found")
if [[ -n $found ]]; then
    echo "$found"
    echo '인터넷을 쓰는 코드가 있다. docs/adr/0027 을 본다.' >&2
    exit 1
fi
echo '인터넷을 쓰는 코드가 없다.'
