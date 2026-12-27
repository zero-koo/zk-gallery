# 웹에 올릴 개인정보처리방침

앱 안의 안내(`strings.xml` 의 `privacy_*`)와 뜻이 같아야 한다. 한쪽을 고치면 다른 쪽도 고친다. 아래 글은 웹에 올리는 것이라 설명이 더 많다. 대괄호는 오너가 정할 자리다. 다 채우기 전에는 올리지 않는다.

- `[개발자 이름]`: 스토어에 보일 개발자 이름과 같게 한다.
- `[문의 이메일]`: 개인 메일함이 아닌 새 주소로 한다. 레포가 공개이고 스토어에도 보인다.
- `[시행일]`: 웹에 올리는 날로 한다.

올리는 방법은 [출시 기준](../specs/release.md#개인정보처리방침-올리기)에, 구글이 요구하는 것은 [그 규칙의 표](../specs/release.md#play-의-규칙)에 있다. 아래 두 글을 한 쪽에 이어 둔다.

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
