# 웹에 올릴 개인정보처리방침

**광고를 켠 앱의 글이다.** 스토어에는 켠 앱을 내므로 이것을 올린다. 광고를 끈 채 내면 이 글은 거짓이 된다. 그때는 [끈 채 내는 법](../specs/release.md#광고를-끈-채-낸다면)을 따른다.

앱 안의 안내(`strings.xml` 의 `privacy_*`)와 뜻이 같아야 한다. 켠 앱은 이름이 `_with_ads` 로 끝나는 글과 `privacy_ads*`, `privacy_purchase*` 를 보인다. 한쪽을 고치면 다른 쪽도 고친다. 아래 글은 웹에 올리는 것이라 설명이 더 많다. 대괄호는 오너가 정할 자리다. 다 채우기 전에는 올리지 않는다.

- `[개발자 이름]`: 스토어에 보일 개발자 이름과 같게 한다.
- `[문의 이메일]`: 개인 메일함이 아닌 새 주소로 한다. 레포가 공개이고 스토어에도 보인다.
- `[시행일]`: 웹에 올리는 날로 한다.

올리는 방법은 [출시 기준](../specs/release.md#개인정보처리방침-올리기)에, 구글이 요구하는 것은 [그 규칙의 표](../specs/release.md#play-의-규칙)에 있다. 아래 다섯 글을 한 쪽에 이어 둔다. 일본어, 중국어, 스페인어는 [용어표](../translations.md)를 따라 옮긴 것이고 원어민이 보지 않았다. 뜻이 갈리면 한국어를 따른다.

## 한국어

> # zk-gallery 개인정보처리방침
>
> 시행일: [시행일]
>
> **사진은 기기를 떠나지 않습니다. 개발자는 아무 자료도 모으지 않습니다.**
>
> zk-gallery 는 개인 개발자 [개발자 이름]이 만든 안드로이드 갤러리 앱입니다. 사진과 기록을 인터넷으로 보내지 않습니다. 인터넷은 [지도를 볼 때](#지도를-볼-때)와 [광고를 받을 때](#광고), [광고 없애기를 샀는지 물을 때](#광고-없애기)만 쓰고, 그때 구글이 받는 것은 아래에 있습니다. 개발자는 사용자의 자료를 받거나 볼 수 없습니다. 계정은 없습니다.
>
> ## 앱이 보는 것
>
> 사용자가 허용한 사진과 그 정보(날짜, 파일 이름, 크기, 들어 있는 폴더)를 화면에 보여 주려고 읽습니다. 안드로이드 14 부터는 고른 사진만 허용할 수 있습니다. 다른 앱에서 이 앱을 골라 사진을 열면, 허용하지 않은 사진이라도 그 앱이 건넨 한 장을 읽어 보여 줍니다.
>
> 사진 파일에는 찍은 곳의 위도와 경도가 적혀 있을 수 있습니다. 앱은 사용자가 찍은 곳 읽기를 직접 켰을 때만 이것을 읽습니다. 기기가 지금 있는 위치는 읽지 않습니다.
>
> ## 기기에 남기는 것
>
> 다음을 앱의 저장 공간에 둡니다. 다른 앱은 볼 수 없습니다.
>
> - 날짜로 빨리 찾기 위한 사진 목록인 색인(기기가 붙인 번호, 날짜, 폴더 번호)
> - 즐겨찾기와 내 앨범(앨범의 이름과 넣은 사진의 번호)
> - 태그(태그의 이름과 단 사진의 번호)
> - 테마와 열 수 같은 설정
> - 작게 줄인 미리보기
> - 찍은 곳 읽기를 켠 경우에만, 사진을 찍은 곳의 위도와 경도
> - 지도를 본 경우에만, 구글의 SDK 가 받아 둔 지도의 그림. 찍은 곳 읽기를 꺼도 남을 수 있습니다. 앱의 저장 공간을 비우면 지워집니다.
> - 켠 경우에만, 오류 기록
> - 광고 없애기를 샀는지
> - 광고가 나온 경우에만, 구글의 SDK 가 광고를 보이려고 둔 파일과 번호. 앱의 저장 공간을 비우면 지워집니다.
>
> 다른 앱에서 연 사진은 보여 주기만 하고 앱의 저장 공간에 복사하지 않습니다.
>
> 구글 백업과 새 기기로 옮기기에는 넣지 않습니다.
>
> ## 지도를 볼 때
>
> 지도 화면은 구글의 Maps SDK for Android 로 그립니다. 찍은 곳 읽기를 켜고 지도 화면을 열 때만 구글에 연결합니다.
>
> - 지도의 그림을 받으려고 보고 있는 지역을 구글에 요청합니다. 지도는 처음에 사진을 찍은 곳들이 보이게 열리므로, 구글은 어느 지역의 지도를 보는지 알 수 있습니다.
> - 구글의 SDK 가 인터넷 주소, 기기 모델과 안드로이드 버전, 지도를 움직이고 키운 것, 지도에서 난 오류, 이 앱에서만 쓰는 가명 번호를 모읍니다.
> - 사진, 찍은 곳의 목록, 지도에 놓인 핀의 자리는 보내지 않습니다.
> - 「구글 지도」나 「구글 지도에서 열기」를 누르면 고른 핀 한 곳의 위도와 경도가 기기의 구글 지도 앱으로 나갑니다.
>
> 구글이 이 자료를 쓰는 방법은 [구글 개인정보처리방침](https://policies.google.com/privacy)에 있습니다. 지도를 열지 않으면 지도 때문에 나가는 것은 없습니다.
>
> ## 광고
>
> 사진, 달력, 앨범 화면의 위에 구글의 광고(Google Mobile Ads SDK)가 나옵니다. 광고 없애기를 사면 광고가 바로 사라지고, 다음에 앱을 켤 때부터 광고 라이브러리를 시작하지 않습니다.
>
> - 사진, 파일과 앨범과 태그의 이름, 찍은 곳, 찾은 글은 광고에 넘기지 않습니다.
> - 구글의 SDK 가 인터넷 주소와 거기서 짐작한 대략의 위치, 기기 모델과 안드로이드 버전, 화면의 크기와 언어, 앱을 켠 것과 광고를 보고 누른 것, 광고에서 난 오류와 속도, 앱과 기기의 가명 번호, 기기에 로그인한 계정에 딸린 가명 번호를 모으고 나눕니다. 구글은 이것을 광고를 보이고, 세고, 가짜 누름을 막는 데 씁니다.
> - 관심사에 맞춘 광고를 받지 않도록 요청합니다. 기기의 광고 ID 를 읽는 권한은 앱에서 뺐습니다.
> - 광고를 누르면 브라우저나 구글 플레이가 열립니다. 그 뒤에는 그곳의 방침을 따릅니다.
>
> 구글이 이 자료를 쓰는 방법은 [구글이 파트너의 앱에서 받은 정보를 쓰는 방법](https://policies.google.com/technologies/partner-sites)에 있습니다.
>
> ## 광고 없애기
>
> 앱은 열릴 때마다 광고 없애기를 샀는지 기기의 구글 플레이에 묻고, 샀는지만 기기에 적습니다. 결제는 구글 플레이가 하며, 앱은 카드 번호나 이름을 받지 않습니다. 구글의 결제 라이브러리는 일이 잘 됐는지와 오류를 구글에 알립니다. 산 뒤에도 그렇습니다.
>
> ## 쓰는 권한
>
> - 사진 보기(`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, 안드로이드 12 이하에서는 `READ_EXTERNAL_STORAGE`): 사진을 보여 줍니다.
> - 사진을 찍은 곳 읽기(`ACCESS_MEDIA_LOCATION`): 찍은 곳 읽기를 켤 때만 씁니다. 안드로이드가 창 없이 허락하기도 하므로, 앱이 먼저 까닭을 보이고 사용자가 시작을 눌러야 읽습니다.
> - 인터넷에 연결하기(`INTERNET`): 지도와 광고, 광고 없애기의 결제에만 씁니다.
> - 구글 플레이로 결제하기(`com.android.vending.BILLING`): 광고 없애기를 사고 되찾는 데 씁니다.
> - 네트워크 연결 상태 보기, 기기를 잠시 깨워 두기, 기기가 켜진 것을 알기, 포그라운드 서비스(`ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`): 지도와 광고, 색인을 만드는 라이브러리가 씁니다.
>
> ## 다른 앱으로 나가는 것
>
> 사용자가 공유를 누르고 받을 앱을 고를 때만 사진이 그 앱으로 나갑니다. 원본 그대로 나가므로 찍은 날짜와 곳, 카메라 같은 정보가 들어 있을 수 있습니다. 받은 앱이 사진을 어떻게 쓰는지는 그 앱의 방침을 따릅니다. 아래의 오류 기록도 직접 공유할 때만 나갑니다. 이 둘과 위의 지도, 광고, 결제 말고는 자료를 주는 곳이 없습니다.
>
> ## 오류 기록
>
> 처음에는 꺼져 있습니다. 켜면 앱이 갑자기 꺼질 때 오류의 종류와 코드의 자리, 앱 버전, 기기 모델, 안드로이드 버전, 오류가 난 사진의 번호를 기기에만 적습니다. 사진과 앨범, 태그의 이름은 적지 않습니다. 사용자가 기록을 보고 직접 공유할 때만 나갑니다.
>
> ## 보호
>
> 앱의 자료는 안드로이드가 다른 앱에서 떼어 놓은 저장 공간에 둡니다. 사진을 전체 화면으로 보는 동안에는 화면을 캡처하거나 녹화할 수 없습니다.
>
> ## 두는 기간과 지우기
>
> - 앱을 지우면 앱이 남긴 자료가 모두 지워집니다. 사진은 기기에 그대로 있습니다.
> - 안드로이드 설정에서 앱의 데이터를 지워도 같습니다.
> - 사진 권한을 모두 끄면 다음에 앱을 열 때 미리보기를 지웁니다.
> - 찍은 곳 읽기를 끄면 읽어 둔 위도와 경도를 바로 지웁니다. 안드로이드 설정에서 권한을 끄면 다음에 앱을 열 때 지웁니다. 사진 파일에 적힌 것은 바꾸지 않습니다.
> - 오류 기록을 끄면 남아 있던 기록을 지웁니다.
> - 개발자가 가진 자료가 없으므로 개발자에게 지워 달라고 할 것은 없습니다. 지도와 광고, 결제에서 구글이 받은 것은 구글의 방침을 따릅니다.
>
> ## 앱 밖의 일
>
> 기기의 사용 정보 공유를 켜 두었으면 안드로이드와 구글 플레이가 앱이 꺼지거나 멈춘 일을 따로 모을 수 있습니다. 이 앱이 보내거나 막을 수 있는 것이 아닙니다. 모인 보고는 구글이 개발자에게 보여 줄 수 있습니다.
>
> ## 어린이
>
> 이 앱은 어린이를 대상으로 만들지 않았습니다.
>
> ## 문의와 바뀐 기록
>
> 문의: [문의 이메일]
>
> 이 방침을 바꾸면 이 쪽에 바뀐 날과 내용을 적습니다.
>
> - [시행일]: 처음 올림

## 영어

> # zk-gallery Privacy Policy
>
> Effective date: [시행일]
>
> **Your photos never leave your device. The developer collects nothing.**
>
> zk-gallery is an Android gallery app made by [개발자 이름], an individual developer. The app doesn't send your photos or records over the internet. The internet is used only [when you view the map](#when-you-view-the-map), [to show ads](#ads), and [to ask whether you bought Remove ads](#remove-ads). What Google receives then is described below. The developer can't receive or see your data. There are no accounts.
>
> ## What the app sees
>
> The app reads the photos you allow, and their date, file name, size, and folder, to show them to you. From Android 14 you can allow only the photos you pick. If you open a photo from another app with this app, it reads the one photo that app hands over and shows it, even if you haven't allowed it here.
>
> A photo file can include the latitude and longitude of where it was taken. The app reads these only if you turn on reading where photos were taken. It doesn't read where your device is now.
>
> ## What is kept on the device
>
> The app keeps the following in its own storage. Other apps can't see it.
>
> - An index, which is a list of photos for finding them by date (the number the device gave each photo, its dates, and its folder number)
> - Your favorites and the albums you made (album names and the numbers of their photos)
> - Your tags (tag names and the numbers of their photos)
> - Settings such as the theme and the number of columns
> - Small previews
> - The latitude and longitude of where photos were taken, only if you turn that on
> - Only if you view the map, the map that Google's SDK downloaded. It may stay after you turn off reading where photos were taken. Clearing the app's storage removes it.
> - A crash log, only if you turn it on
> - Whether you bought Remove ads
> - Only if ads were shown, files and IDs that Google's SDK keeps for showing ads. Clearing the app's storage removes them.
>
> A photo you open from another app is only shown. It is not copied into the app's storage.
>
> These are left out of Google backup and transfers to a new device.
>
> ## When you view the map
>
> The map is drawn by Google's Maps SDK for Android. The app connects to Google only when you have turned on reading where photos were taken and you open the map.
>
> - To download the map, the app asks Google for the area you are looking at. The map opens on the area where your photos were taken, so Google can tell which area you are looking at.
> - Google's SDK collects your internet address, device model and Android version, how you move and zoom the map, errors in the map, and a pseudonymous ID used only in this app.
> - Your photos, the list of places, and the positions of the pins are not sent.
> - If you tap Google Maps or Open in Google Maps, the latitude and longitude of the one pin you chose go to the Google Maps app on your device.
>
> How Google uses this data is covered by the [Google Privacy Policy](https://policies.google.com/privacy). If you don't open the map, nothing is sent because of it.
>
> ## Ads
>
> Google ads (Google Mobile Ads SDK) appear at the top of the photos, calendar, and albums screens. If you buy Remove ads, the ads go away at once, and the app doesn't start the ads library from the next time it launches.
>
> - Your photos, the names of files, albums, and tags, where photos were taken, and what you search for are never passed to ads.
> - Google's SDK collects and shares your internet address and the approximate location it suggests, device model and Android version, screen size and language, opening the app and seeing or tapping ads, errors and speed of the ads, pseudonymous IDs of the app and device, and pseudonymous IDs tied to accounts signed in on the device. Google uses them to show and count ads and to stop fake taps.
> - The app asks for ads that aren't based on your interests. It gives up the permission to read your device's advertising ID.
> - Tapping an ad opens your browser or Google Play. Their policies apply from there.
>
> How Google uses this data is described in [How Google uses information from sites or apps that use our services](https://policies.google.com/technologies/partner-sites).
>
> ## Remove ads
>
> Each time you open the app, it asks Google Play on your device whether you bought Remove ads, and it keeps only that fact on the device. Google Play handles the payment, and the app doesn't receive your card number or name. Google's billing library tells Google whether it worked and about errors, even after you buy.
>
> ## Permissions
>
> - Seeing photos (`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, and `READ_EXTERNAL_STORAGE` on Android 12 and earlier): to show your photos.
> - Reading where photos were taken (`ACCESS_MEDIA_LOCATION`): used only when you turn that on. Android may allow it without asking you, so the app first explains why and reads nothing until you tap Start.
> - Connecting to the internet (`INTERNET`): used only for the map, ads, and buying Remove ads.
> - Paying through Google Play (`com.android.vending.BILLING`): used to buy and restore Remove ads.
> - Seeing whether a network is connected, keeping the device awake for a moment, knowing when the device starts, and foreground services (`ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`): used by the libraries for the map, ads, and the index.
>
> ## What goes to other apps
>
> A photo goes to another app only when you tap Share and pick that app. It is the original file, so it can include the date, place, and camera. How that app uses the photo is up to its own policy. The crash log below also leaves only when you share it. Apart from these and the map, ads, and purchase above, the app shares nothing.
>
> ## Crash log
>
> It is off at first. When it is on and the app stops unexpectedly, the app writes the kind of error, where in the code it happened, the app version, the device model, the Android version, and the number of a photo with a problem. It is written on the device only. Photo names, album names, and tag names are not written. The log leaves the device only when you look at it and share it yourself.
>
> ## Protection
>
> The app's data is in storage that Android keeps apart from other apps. The screen can't be captured or recorded while a photo is open in full screen.
>
> ## How long data is kept and how to delete it
>
> - Uninstalling the app deletes everything the app kept. Your photos stay on the device.
> - Clearing the app's data in Android settings does the same.
> - If you turn off all photo access, the previews are deleted the next time you open the app.
> - Turning off reading where photos were taken deletes the latitudes and longitudes right away. If you take the permission away in Android settings, they are deleted the next time you open the app. What is saved in your photo files doesn't change.
> - Turning off the crash log deletes the log.
> - The developer holds no data, so there is nothing to ask the developer to delete. What Google received through the map, ads, and purchases is covered by Google's policy.
>
> ## Outside the app
>
> If sharing usage data is on for your device, Android and Google Play may collect reports of the app crashing or freezing. This app doesn't send them and can't stop them. Google may show those reports to the developer.
>
> ## Children
>
> This app is not made for children.
>
> ## Contact and changes
>
> Contact: [문의 이메일]
>
> If this policy changes, the date and the change are listed on this page.
>
> - [시행일]: First published

## 일본어

> # zk-gallery プライバシー ポリシー
>
> 施行日: [시행일]
>
> **写真がデバイスの外に出ることはありません。開発者は何のデータも集めません。**
>
> zk-gallery は、個人開発者の [개발자 이름] が作った Android 用のギャラリーアプリです。写真や記録をインターネットに送りません。インターネットは、[地図を表示するとき](#地図を表示するとき)、[広告を受け取るとき](#広告)、[「広告を削除」を購入したかをたずねるとき](#広告を削除)だけ使い、そのとき Google が受け取るものは下に書いてあります。開発者が利用者のデータを受け取ったり見たりすることはできません。アカウントはありません。
>
> ## アプリが見るもの
>
> 利用者が許可した写真とその情報（日付、ファイル名、サイズ、入っているフォルダ）を、画面に表示するために読み取ります。Android 14 からは、選択した写真だけを許可できます。ほかのアプリからこのアプリを選んで写真を開くと、許可していない写真でも、そのアプリが渡した1枚を読み取って表示します。
>
> 写真ファイルには、撮影場所の緯度と経度が記録されていることがあります。アプリは、利用者が撮影場所の読み取りを自分でオンにしたときだけこれを読み取ります。デバイスの現在地は読み取りません。
>
> ## デバイスに残すもの
>
> 次のものをアプリのストレージに保存します。ほかのアプリからは見えません。
>
> - 日付ですばやく探すための写真の一覧である索引（デバイスが付けた番号、日付、フォルダの番号）
> - お気に入りとマイアルバム（アルバムの名前と、追加した写真の番号）
> - タグ（タグの名前と、付けた写真の番号）
> - テーマや列数などの設定
> - 小さなプレビュー
> - 撮影場所の読み取りをオンにした場合だけ、撮影場所の緯度と経度
> - 地図を表示した場合だけ、Google の SDK が受け取った地図の画像。撮影場所の読み取りをオフにしても残ることがあります。アプリのストレージを消去すると消えます。
> - オンにした場合だけ、エラーの記録
> - 「広告を削除」を購入したか
> - 広告が表示された場合だけ、Google の SDK が広告を表示するために置いたファイルと識別番号。アプリのストレージを消去すると消えます。
>
> ほかのアプリから開いた写真は表示するだけで、アプリのストレージにコピーしません。
>
> Google のバックアップや新しいデバイスへの移行には含めません。
>
> ## 地図を表示するとき
>
> 地図の画面は、Google の Maps SDK for Android で描きます。撮影場所の読み取りをオンにして地図の画面を開いたときだけ、Google に接続します。
>
> - 地図の画像を受け取るために、見ている地域を Google にリクエストします。地図は最初に写真を撮った場所が見えるように開くため、Google にはどの地域の地図を見ているかがわかります。
> - Google の SDK は、IP アドレス、デバイスの機種と Android のバージョン、地図の移動や拡大の操作、地図で起きたエラー、このアプリだけで使う仮名の識別番号を集めます。
> - 写真、撮影場所の一覧、地図に置かれたピンの位置は送りません。
> - 「Google マップ」や「Google マップで開く」をタップすると、選んだピン1か所の緯度と経度がデバイスの Google マップ アプリに渡されます。
>
> Google がこれらのデータをどう使うかは、[Google プライバシー ポリシー](https://policies.google.com/privacy)に書いてあります。地図を開かなければ、地図のために送られるものはありません。
>
> ## 広告
>
> 写真、カレンダー、アルバムの画面の上に、Google の広告（Google Mobile Ads SDK）が表示されます。「広告を削除」を購入すると広告はすぐに消え、次にアプリを起動したときから広告のライブラリを開始しません。
>
> - 写真、ファイルとアルバムとタグの名前、撮影場所、検索した文字は広告に渡しません。
> - Google の SDK は、IP アドレスとそこから推測したおおよその位置、デバイスの機種と Android のバージョン、画面のサイズと言語、アプリを開いたことや広告を見たりタップしたりしたこと、広告で起きたエラーと速度、アプリとデバイスの仮名の識別番号、デバイスにログインしているアカウントに結び付いた仮名の識別番号を集め、共有します。Google はこれらを、広告を表示し、数え、不正なタップを防ぐために使います。
> - 興味や関心に合わせた広告を受け取らないように求めます。デバイスの広告 ID を読み取る権限はアプリから外しています。
> - 広告をタップすると、ブラウザか Google Play が開きます。その先は、それぞれのポリシーに従います。
>
> Google がこれらのデータをどう使うかは、[Google のサービスを使用するサイトやアプリから収集した情報の Google による使用](https://policies.google.com/technologies/partner-sites)に書いてあります。
>
> ## 広告を削除
>
> アプリは開くたびに「広告を削除」を購入したかをデバイスの Google Play にたずね、購入したかどうかだけをデバイスに保存します。支払いは Google Play が行い、アプリはカード番号や名前を受け取りません。Google の支払いのライブラリは、うまくいったかどうかとエラーを Google に知らせます。購入したあとも同じです。
>
> ## 使う権限
>
> - 写真を見る（`READ_MEDIA_IMAGES`、`READ_MEDIA_VISUAL_USER_SELECTED`、Android 12 以前では `READ_EXTERNAL_STORAGE`）: 写真を表示します。
> - 撮影場所を読み取る（`ACCESS_MEDIA_LOCATION`）: 撮影場所の読み取りをオンにするときだけ使います。Android が確認なしで許可することもあるため、アプリが先に理由を示し、利用者が「開始」をタップするまで読み取りません。
> - インターネットに接続する（`INTERNET`）: 地図、広告、「広告を削除」の購入だけに使います。
> - Google Play で支払う（`com.android.vending.BILLING`）: 「広告を削除」の購入と復元に使います。
> - ネットワークの接続状態の確認、デバイスのスリープを一時的に防ぐこと、デバイスの起動を知ること、フォアグラウンド サービス（`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`FOREGROUND_SERVICE`）: 地図、広告、索引のためのライブラリが使います。
>
> ## ほかのアプリに渡されるもの
>
> 利用者が「共有」をタップして相手のアプリを選んだときだけ、写真がそのアプリに渡されます。元のファイルのままなので、撮影した日付や場所、カメラなどの情報が含まれることがあります。受け取ったアプリが写真をどう使うかは、そのアプリのポリシーに従います。下のエラーの記録も、自分で共有したときだけ渡されます。この2つと上の地図、広告、購入のほかに、データを渡す相手はありません。
>
> ## エラーの記録
>
> 最初はオフです。オンにすると、アプリが突然終了したときに、エラーの種類とコードの位置、アプリのバージョン、デバイスの機種、Android のバージョン、エラーが起きた写真の番号をデバイスだけに書き残します。写真、アルバム、タグの名前は書きません。利用者が記録を見て自分で共有したときだけ渡されます。
>
> ## 保護
>
> アプリのデータは、Android がほかのアプリから切り離したストレージに置きます。写真を全画面で表示している間は、スクリーンショットや画面の録画ができません。
>
> ## 保存期間と削除
>
> - アプリを削除すると、アプリが残したデータはすべて消えます。写真はデバイスに残ります。
> - Android の設定でアプリのデータを消去しても同じです。
> - 写真の権限をすべてオフにすると、次にアプリを開いたときにプレビューを削除します。
> - 撮影場所の読み取りをオフにすると、読み取った緯度と経度をすぐに削除します。Android の設定で権限を取り消した場合は、次にアプリを開いたときに削除します。写真ファイルに記録されたものは変わりません。
> - エラーの記録をオフにすると、残っていた記録を削除します。
> - 開発者が持っているデータはないため、開発者に削除を依頼するものはありません。地図、広告、購入で Google が受け取ったものは、Google のポリシーに従います。
>
> ## アプリの外のこと
>
> デバイスの使用状況データの共有をオンにしていると、Android と Google Play がアプリの異常終了や停止を別に集めることがあります。このアプリが送っているものではなく、止めることもできません。集められたレポートを Google が開発者に見せることがあります。
>
> ## 子ども
>
> このアプリは子ども向けに作られたものではありません。
>
> ## お問い合わせと変更の記録
>
> お問い合わせ: [문의 이메일]
>
> このポリシーを変更したときは、このページに変更した日と内容を書きます。
>
> - [시행일]: 初版

## 중국어(번체)

> # zk-gallery 隱私權政策
>
> 生效日期：[시행일]
>
> **你的相片不會離開裝置。開發者不會收集任何資料。**
>
> zk-gallery 是由個人開發者 [개발자 이름] 製作的 Android 圖庫應用程式。它不會透過網際網路傳送你的相片或記錄。只有在[查看地圖](#查看地圖時)、[接收廣告](#廣告)，以及[詢問你是否購買了「移除廣告」](#移除廣告)時，才會使用網際網路，屆時 Google 會收到的內容說明如下。開發者無法接收或查看你的資料。沒有帳號。
>
> ## 應用程式會看到什麼
>
> 應用程式會讀取你允許的相片及其資訊（日期、檔案名稱、大小、所在資料夾），以便顯示在畫面上。從 Android 14 起，你可以只允許選取的相片。如果你從其他應用程式選擇用這個應用程式開啟相片，即使沒有允許存取該相片，也會讀取並顯示該應用程式交付的那一張。
>
> 相片檔案可能記錄了拍攝地點的緯度和經度。只有在你自行開啟讀取拍攝地點後，應用程式才會讀取這些資料。不會讀取裝置目前的位置。
>
> ## 保存在裝置上的內容
>
> 應用程式會將下列內容保存在自己的儲存空間。其他應用程式無法查看。
>
> - 用來依日期快速尋找的相片清單，也就是索引（裝置給的編號、日期、資料夾編號）
> - 收藏和我的相簿（相簿名稱，以及其中相片的編號）
> - 標籤（標籤名稱，以及加上標籤的相片編號）
> - 主題和欄數等設定
> - 縮小的預覽圖
> - 只有在開啟讀取拍攝地點時，才會保存拍攝地點的緯度和經度
> - 只有在查看過地圖時，才會保存 Google 的 SDK 所下載的地圖影像。關閉讀取拍攝地點後仍可能保留。清除應用程式的儲存空間後就會移除。
> - 只有在開啟時，才會保存錯誤記錄
> - 是否購買了「移除廣告」
> - 只有在顯示過廣告時，才會保存 Google 的 SDK 為了顯示廣告而放置的檔案和識別碼。清除應用程式的儲存空間後就會移除。
>
> 從其他應用程式開啟的相片只會顯示，不會複製到應用程式的儲存空間。
>
> 這些內容不會納入 Google 備份或轉移到新裝置。
>
> ## 查看地圖時
>
> 地圖畫面使用 Google 的 Maps SDK for Android 繪製。只有在你開啟讀取拍攝地點並開啟地圖畫面時，才會連線到 Google。
>
> - 為了下載地圖影像，應用程式會向 Google 要求你正在查看的地區的地圖。地圖一開始會顯示你拍攝相片的地區，因此 Google 會知道你正在查看哪個地區的地圖。
> - Google 的 SDK 會收集 IP 位址、裝置型號和 Android 版本、移動和縮放地圖的操作、地圖發生的錯誤，以及只在這個應用程式中使用的假名識別碼。
> - 相片、拍攝地點清單，以及地圖上圖釘的位置都不會傳送。
> - 輕觸「Google 地圖」或「在 Google 地圖中開啟」時，所選的那一個圖釘的緯度和經度會傳送到裝置上的 Google 地圖應用程式。
>
> Google 如何使用這些資料，請參閱 [Google 隱私權政策](https://policies.google.com/privacy)。如果沒有開啟地圖，就不會因為地圖而傳送任何內容。
>
> ## 廣告
>
> 相片、日曆和相簿畫面的上方會顯示 Google 廣告（Google Mobile Ads SDK）。購買「移除廣告」後，廣告會立即消失，而且從下次啟動應用程式起，不會再啟動廣告程式庫。
>
> - 相片、檔案、相簿和標籤的名稱、拍攝地點，以及你搜尋的文字，都不會交給廣告。
> - Google 的 SDK 會收集並分享 IP 位址和由此推測的大致位置、裝置型號和 Android 版本、螢幕大小和語言、開啟應用程式以及看到或輕觸廣告的情形、廣告發生的錯誤和速度、應用程式和裝置的假名識別碼，以及與裝置上已登入帳號相關的假名識別碼。Google 用這些資料來顯示和計算廣告，並防止虛假的輕觸。
> - 應用程式會要求不根據你的興趣選擇廣告，也移除了讀取裝置廣告 ID 的權限。
> - 輕觸廣告會開啟瀏覽器或 Google Play，之後適用它們各自的政策。
>
> Google 如何使用這些資料，請參閱 [Google 如何使用採用 Google 服務的網站或應用程式所提供的資訊](https://policies.google.com/technologies/partner-sites)。
>
> ## 移除廣告
>
> 每次開啟應用程式時，都會向裝置上的 Google Play 詢問你是否購買了「移除廣告」，並且只在裝置上記下是否購買。付款由 Google Play 處理，應用程式不會收到你的卡號或姓名。Google 的付款程式庫會將是否成功和發生的錯誤告知 Google，購買之後也是如此。
>
> ## 使用的權限
>
> - 查看相片（`READ_MEDIA_IMAGES`、`READ_MEDIA_VISUAL_USER_SELECTED`，在 Android 12 以下版本為 `READ_EXTERNAL_STORAGE`）：用來顯示相片。
> - 讀取拍攝地點（`ACCESS_MEDIA_LOCATION`）：只有在開啟讀取拍攝地點時才會使用。Android 有時會不經詢問就允許，因此應用程式會先說明原因，在你輕觸「開始」之前不會讀取。
> - 連線到網際網路（`INTERNET`）：只用於地圖、廣告和購買「移除廣告」。
> - 透過 Google Play 付款（`com.android.vending.BILLING`）：用來購買和還原「移除廣告」。
> - 查看網路連線狀態、讓裝置暫時保持喚醒、得知裝置已開機，以及前景服務（`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`FOREGROUND_SERVICE`）：由地圖、廣告和索引所用的程式庫使用。
>
> ## 傳送到其他應用程式的內容
>
> 只有在你輕觸「分享」並選擇應用程式後，相片才會傳送到該應用程式。傳送的是原始檔案，因此可能包含拍攝日期、地點和相機等資訊。該應用程式如何使用相片，依其政策而定。下述的錯誤記錄也只有在你自行分享時才會傳送。除了這兩項和上述的地圖、廣告、購買之外，不會將資料提供給任何對象。
>
> ## 錯誤記錄
>
> 一開始是關閉的。開啟後，應用程式意外停止時，只會在裝置上記下錯誤的類型、在程式碼中的位置、應用程式版本、裝置型號、Android 版本，以及發生錯誤的相片編號。不會記下相片、相簿和標籤的名稱。只有在你查看記錄並自行分享時才會傳送。
>
> ## 保護
>
> 應用程式的資料保存在 Android 與其他應用程式隔離的儲存空間中。以全螢幕查看相片時，無法擷取或錄製螢幕畫面。
>
> ## 保存期間與刪除方式
>
> - 刪除應用程式後，應用程式保存的資料會全部刪除。相片仍會留在裝置上。
> - 在 Android 設定中清除應用程式的資料，效果相同。
> - 如果關閉所有相片權限，下次開啟應用程式時會刪除預覽圖。
> - 關閉讀取拍攝地點後，會立即刪除已讀取的緯度和經度。如果在 Android 設定中取消權限，則會在下次開啟應用程式時刪除。相片檔案中記錄的內容不會改變。
> - 關閉錯誤記錄後，會刪除現有的記錄。
> - 開發者沒有持有任何資料，因此沒有需要請開發者刪除的內容。Google 透過地圖、廣告和購買所收到的資料，依 Google 的政策處理。
>
> ## 應用程式以外的事
>
> 如果裝置已開啟分享使用資料，Android 和 Google Play 可能會另外收集應用程式當機或停止回應的報告。這不是由這個應用程式傳送的，也無法阻止。Google 可能會將收集到的報告提供給開發者查看。
>
> ## 兒童
>
> 這個應用程式並非為兒童製作。
>
> ## 聯絡方式與變更記錄
>
> 聯絡方式：[문의 이메일]
>
> 如果變更這份政策，會在這個頁面列出變更的日期和內容。
>
> - [시행일]：首次發布

## 스페인어

> # Política de privacidad de zk-gallery
>
> Fecha de entrada en vigor: [시행일]
>
> **Tus fotos nunca salen de tu dispositivo. La persona que desarrolla la app no recopila nada.**
>
> zk-gallery es una galería para Android creada por [개발자 이름], que la desarrolla a título individual. La app no envía tus fotos ni tus registros por internet. Internet se usa solo [cuando ves el mapa](#cuando-ves-el-mapa), [para mostrar anuncios](#anuncios) y [para preguntar si compraste Quitar anuncios](#quitar-anuncios), y lo que Google recibe en esos momentos se describe más abajo. Quien desarrolla la app no puede recibir ni ver tus datos. No hay cuentas.
>
> ## Qué ve la app
>
> La app lee las fotos que permites y su información (fecha, nombre del archivo, tamaño y carpeta) para mostrártelas. A partir de Android 14 puedes permitir solo las fotos que elijas. Si abres una foto desde otra app con esta, lee y muestra la única foto que esa app le entrega, aunque no la hayas permitido aquí.
>
> El archivo de una foto puede incluir la latitud y la longitud del lugar donde se tomó. La app las lee solo si activas la lectura de dónde se tomaron las fotos. No lee dónde está ahora tu dispositivo.
>
> ## Qué se guarda en el dispositivo
>
> La app guarda lo siguiente en su propio almacenamiento. Otras apps no pueden verlo.
>
> - Un índice, que es una lista de fotos para encontrarlas por fecha (el número que el dispositivo dio a cada foto, sus fechas y el número de su carpeta)
> - Tus favoritos y los álbumes que creaste (los nombres de los álbumes y los números de sus fotos)
> - Tus etiquetas (los nombres de las etiquetas y los números de sus fotos)
> - La configuración, como el tema y el número de columnas
> - Vistas previas pequeñas
> - La latitud y la longitud de donde se tomaron las fotos, solo si lo activas
> - Solo si ves el mapa, el mapa que descargó el SDK de Google. Puede seguir ahí después de desactivar la lectura de dónde se tomaron las fotos. Se elimina al borrar el almacenamiento de la app.
> - Un registro de errores, solo si lo activas
> - Si compraste Quitar anuncios
> - Solo si se mostraron anuncios, los archivos e identificadores que el SDK de Google guarda para mostrarlos. Se eliminan al borrar el almacenamiento de la app.
>
> Las fotos que abres desde otra app solo se muestran. No se copian en el almacenamiento de la app.
>
> Nada de esto se incluye en la copia de seguridad de Google ni en la transferencia a un dispositivo nuevo.
>
> ## Cuando ves el mapa
>
> El mapa se dibuja con el Maps SDK for Android de Google. La app se conecta a Google solo cuando has activado la lectura de dónde se tomaron las fotos y abres el mapa.
>
> - Para descargar el mapa, la app pide a Google la zona que estás viendo. El mapa se abre en la zona donde tomaste tus fotos, así que Google puede saber qué zona estás viendo.
> - El SDK de Google recopila tu dirección IP, el modelo del dispositivo y la versión de Android, cómo mueves y amplías el mapa, los errores del mapa y un identificador seudónimo que se usa solo en esta app.
> - No se envían tus fotos, la lista de lugares ni la posición de los marcadores.
> - Si tocas Google Maps o Abrir en Google Maps, la latitud y la longitud del único marcador que elegiste pasan a la app Google Maps de tu dispositivo.
>
> El uso que Google hace de estos datos se explica en la [Política de Privacidad de Google](https://policies.google.com/privacy). Si no abres el mapa, no se envía nada por su causa.
>
> ## Anuncios
>
> En la parte superior de las pantallas de fotos, calendario y álbumes aparecen anuncios de Google (Google Mobile Ads SDK). Si compras Quitar anuncios, desaparecen de inmediato y, desde la próxima vez que se inicia, la app no arranca la biblioteca de anuncios.
>
> - Tus fotos, los nombres de archivos, álbumes y etiquetas, dónde se tomaron las fotos y lo que buscas nunca se pasan a los anuncios.
> - El SDK de Google recopila y comparte tu dirección IP y la ubicación aproximada que indica, el modelo del dispositivo y la versión de Android, el tamaño y el idioma de la pantalla, que abres la app y ves o tocas anuncios, los errores y la velocidad de los anuncios, los identificadores seudónimos de la app y del dispositivo, y los identificadores seudónimos vinculados a las cuentas con sesión iniciada en el dispositivo. Google los usa para mostrar y contar los anuncios y para impedir toques falsos.
> - La app pide anuncios que no se basen en tus intereses. Renuncia al permiso para leer el ID de publicidad del dispositivo.
> - Al tocar un anuncio se abre el navegador o Google Play. A partir de ahí se aplican sus políticas.
>
> El uso que Google hace de estos datos se explica en [Cómo utiliza Google la información de sitios web o aplicaciones que utilizan sus servicios](https://policies.google.com/technologies/partner-sites).
>
> ## Quitar anuncios
>
> Cada vez que abres la app, pregunta a Google Play en tu dispositivo si compraste Quitar anuncios, y guarda en el dispositivo solo ese dato. Google Play se encarga del pago, y la app no recibe tu número de tarjeta ni tu nombre. La biblioteca de pagos de Google informa a Google de si funcionó y de los errores, también después de comprar.
>
> ## Permisos
>
> - Ver las fotos (`READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED` y, en Android 12 y versiones anteriores, `READ_EXTERNAL_STORAGE`): para mostrar tus fotos.
> - Leer dónde se tomaron las fotos (`ACCESS_MEDIA_LOCATION`): se usa solo cuando activas esa función. Android puede concederlo sin preguntarte, así que la app primero explica el motivo y no lee nada hasta que tocas Empezar.
> - Conectarse a internet (`INTERNET`): se usa solo para el mapa, los anuncios y la compra de Quitar anuncios.
> - Pagar con Google Play (`com.android.vending.BILLING`): se usa para comprar y restaurar Quitar anuncios.
> - Ver si hay una red conectada, mantener activo el dispositivo un momento, saber cuándo se enciende y usar servicios en primer plano (`ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`): los usan las bibliotecas del mapa, de los anuncios y del índice.
>
> ## Qué pasa a otras apps
>
> Una foto pasa a otra app solo cuando tocas Compartir y eliges esa app. Es el archivo original, así que puede incluir la fecha, el lugar y la cámara. El uso que esa app haga de la foto se rige por su propia política. El registro de errores que se describe abajo también sale solo cuando lo compartes. Aparte de esto y del mapa, los anuncios y la compra, la app no comparte nada.
>
> ## Registro de errores
>
> Al principio está desactivado. Cuando está activado y la app se cierra de forma inesperada, anota el tipo de error, en qué parte del código ocurrió, la versión de la app, el modelo del dispositivo, la versión de Android y el número de la foto con el problema. Se anota solo en el dispositivo. No se anotan los nombres de las fotos, los álbumes ni las etiquetas. El registro sale del dispositivo solo cuando lo miras y lo compartes tú.
>
> ## Protección
>
> Los datos de la app están en un almacenamiento que Android mantiene separado de las demás apps. No se puede capturar ni grabar la pantalla mientras una foto está abierta en pantalla completa.
>
> ## Cuánto tiempo se guardan los datos y cómo eliminarlos
>
> - Al desinstalar la app se elimina todo lo que guardó. Tus fotos siguen en el dispositivo.
> - Borrar los datos de la app en la configuración de Android tiene el mismo efecto.
> - Si desactivas todo el acceso a las fotos, las vistas previas se eliminan la próxima vez que abras la app.
> - Al desactivar la lectura de dónde se tomaron las fotos, las latitudes y longitudes se eliminan de inmediato. Si retiras el permiso en la configuración de Android, se eliminan la próxima vez que abras la app. Lo que está guardado en los archivos de tus fotos no cambia.
> - Al desactivar el registro de errores se elimina el registro.
> - Quien desarrolla la app no tiene ningún dato, así que no hay nada que pedirle que elimine. Lo que Google recibió por el mapa, los anuncios y las compras se rige por la política de Google.
>
> ## Fuera de la app
>
> Si tu dispositivo comparte datos de uso, Android y Google Play pueden recopilar informes de cierres o bloqueos de la app. Esta app no los envía ni puede impedirlo. Google puede mostrar esos informes a quien desarrolla la app.
>
> ## Menores
>
> Esta app no está hecha para niños.
>
> ## Contacto y cambios
>
> Contacto: [문의 이메일]
>
> Si esta política cambia, la fecha y el cambio se indican en esta página.
>
> - [시행일]: Primera publicación
