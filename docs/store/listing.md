# 스토어 글과 그림

**광고를 켠 앱의 글이다.** 스토어에는 켠 앱을 낸다. 끈 채 내면 [이 방법](../specs/release.md#광고를-끈-채-낸다면)을 따른다.

Play Console 의 「스토어 등록정보」에 붙여 넣을 글이다. 앱에 있는 기능만 적는다. 기능이 바뀌면 여기도 고친다. 규격은 2026-12-25 에 [앱 만들기](https://support.google.com/googleplay/android-developer/answer/9859152?hl=en)와 [미리보기 자료](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en)에서 확인했다.

| 글 | 제한 | 한국어 | 영어 | 일본어 | 중국어(번체) | 스페인어 |
|---|---|---|---|---|---|---|
| 앱 이름 | 30자 | 10 | 10 | 10 | 10 | 10 |
| 짧은 설명 | 80자 | 51 | 77 | 55 | 36 | 75 |
| 자세한 설명 | 4,000자 | 1,475 | 2,839 | 1,455 | 1,098 | 3,204 |

글자 수는 빈칸과 줄바꿈을 넣어 셌다. 한글도 한 글자로 센다. 고친 뒤에는 다시 센다.

```sh
python3 -c 'import re; [print(len(t)) for t in re.findall(r"```text\n(.*?)\n```", open("docs/store/listing.md").read(), re.S)]'
```

기본 언어는 한국어로 하고 영어(미국), 일본어, 중국어(번체), 중국어(홍콩), 스페인어(스페인), 스페인어(중남미)를 더한다. 중국어 둘에는 같은 글을, 스페인어 둘에도 같은 글을 넣는다. 용어는 [용어표](../translations.md)를 따르고, 일본어와 중국어, 스페인어의 글은 원어민이 보지 않았다. 분류는 앱, 「사진」(Photography)이다. 구글의 [분류표](https://support.google.com/googleplay/android-developer/answer/9859673?hl=en)가 사진 관리 앱을 여기에 넣는다. 광고가 있고, 앱 안에서 사는 것(광고 없애기)이 있다. Play 가 그 표시를 저절로 붙인다.

## 한국어

앱 이름

```text
zk-gallery
```

짧은 설명

```text
기기 안의 사진을 시간순 격자, 달력, 지도로 보는 갤러리. 사진은 기기를 떠나지 않습니다.
```

자세한 설명

```text
zk-gallery 는 휴대폰에 있는 사진을 보는 갤러리입니다. 사진을 인터넷으로 보내지 않습니다. 인터넷은 지도와 광고, 결제에만 씁니다. 계정은 없습니다.

사진, 달력, 앨범 화면의 위에 광고가 하나 있습니다. 광고 없애기를 한 번 사면 사라집니다.

사진 보기
• 최근 사진부터 날마다 나눠 보여 줍니다.
• 두 손가락으로 벌리고 오므려 한 줄에 놓이는 사진의 수를 바꿉니다.
• 오른쪽 손잡이를 끌어 먼 달로 갑니다.
• 사진을 누르면 전체 화면으로 열립니다. 옆으로 넘기거나 아래의 작은 사진을 골라 옮겨 가고, 확대하고, 아래로 쓸어 닫습니다.
• 파일 앱 같은 다른 앱에서 누른 사진도 이 앱으로 열 수 있습니다.

달력
• 날짜마다 그날의 사진 한 장을, 달마다 장수를 보여 줍니다.
• 날짜를 누르면 그날 찍은 사진만 봅니다.

지도
• 사진을 찍은 곳에 놓아 보여 줍니다. 가까운 사진은 하나로 묶입니다.
• 묶음을 누르면 그곳에서 찍은 사진만 봅니다.
• 직접 켜야 쓸 수 있고, 구글 지도에 연결합니다.

앨범, 태그, 즐겨찾기
• 기기의 폴더가 그대로 앨범으로 보입니다.
• 내 앨범을 만들어 사진을 모읍니다. 사진을 복사하지 않으며, 앨범을 지워도 사진은 남습니다.
• 사진 한 장에 태그를 여러 개 답니다. 「가족/제주」처럼 빗금으로 층을 나누고 이름으로 찾습니다.
• 별을 준 사진은 즐겨찾기에 모입니다.

여러 장 한 번에
• 길게 누른 채 끌어 여러 장을 고릅니다.
• 고른 사진을 공유하고, 앨범에 넣고, 태그를 달고, 즐겨찾기하고, 휴지통으로 보냅니다.

휴지통
• 휴지통의 사진을 되돌리거나 완전히 지웁니다.
• 사진마다 완전히 지워질 날을 보여 줍니다.

접는 휴대폰
• 펼치면 사진이 더 많이 보입니다.
• 접은 화면과 펼친 화면의 열 수를 따로 기억합니다.

개인정보
• 사진을 보는 권한을 묻습니다. 안드로이드 14 부터는 고른 사진만 보여 줄 수도 있습니다.
• 사진을 찍은 곳은 직접 켰을 때만 읽고, 끄면 지웁니다. 기기가 지금 있는 위치는 읽지 않습니다.
• 지도를 열면 구글이 어느 지역의 지도를 보는지 알 수 있습니다. 사진과 찍은 곳의 목록은 보내지 않습니다.
• 광고는 구글이 보여 줍니다. 사진, 앨범과 태그의 이름, 찍은 곳은 광고에 넘기지 않습니다. 관심사에 맞춘 광고는 받지 않습니다.
• 사진은 직접 공유할 때만 다른 앱으로 나갑니다. 원본 그대로 나가므로 찍은 곳이 들어 있을 수 있습니다.
• 전체 화면으로 보는 동안에는 화면을 캡처할 수 없습니다.

알아 두세요
• 동영상은 보여 주지 않습니다. 사진을 편집하는 기능은 없습니다.
• 이름이 점으로 시작하는 폴더와 .nomedia 파일이 있는 폴더의 사진은 볼 수 없습니다.
• 즐겨찾기와 내 앨범, 태그는 이 앱 안에만 있고 백업되지 않습니다. 앱을 지우면 함께 지워집니다. 사진은 기기에 남습니다.

안드로이드 11 이상에서 쓸 수 있습니다. 한국어, 영어, 일본어, 중국어(번체), 스페인어를 지원합니다.
```

## 영어

앱 이름

```text
zk-gallery
```

짧은 설명

```text
Browse your photos by date, calendar, or map. Photos never leave your device.
```

자세한 설명

```text
zk-gallery is a gallery for the photos on your phone. It doesn't send your photos over the internet. The internet is used only for the map, ads, and purchases. There are no accounts.

There is one ad at the top of the photos, calendar, and albums screens. Buy Remove ads once and it goes away.

Photos
• See your photos day by day, newest first.
• Pinch to change how many photos fit in a row.
• Drag the handle on the right to jump to an earlier month.
• Tap a photo to open it in full screen. Swipe to the next one, zoom in, or swipe down to close.
• You can also open photos you tap in other apps, such as a file manager.

Calendar
• Each day shows one of its photos, and each month shows how many it has.
• Tap a day to see only the photos from that day.

Map
• See your photos where they were taken. Photos taken close together are grouped.
• Tap a group to see only the photos from that place.
• The map is off until you turn it on, and it connects to Google Maps.

Albums, tags, and favorites
• Folders on your device show up as albums.
• Make your own albums. Photos aren't copied, and deleting an album keeps its photos.
• Put several tags on a photo. Use a slash for levels, like family/jeju, and find tags by name.
• Photos you star are gathered in Favorites.

Many photos at once
• Touch and hold, then drag to select several photos.
• Share them, add them to an album, tag them, star them, or move them to the trash.

Trash
• Restore photos from the trash or delete them permanently.
• Each photo shows the date it will be deleted permanently.

Foldable phones
• Unfold your phone to see more photos at once.
• The folded and unfolded screens each remember their own number of columns.

Privacy
• The app asks to see your photos. From Android 14 you can show it just the photos you pick.
• It reads where photos were taken only if you turn that on, and deletes it when you turn it off. It doesn't read where your device is now.
• When you open the map, Google can tell which area you are looking at. Your photos and the list of places are not sent.
• Ads are shown by Google. Your photos, the names of albums and tags, and where photos were taken are never passed to ads. The app asks for ads that aren't based on your interests.
• A photo goes to another app only when you share it. It is the original file, so it can include the place it was taken.
• The screen can't be captured while a photo is open in full screen.

Good to know
• Videos aren't shown, and there is no photo editing.
• Photos in folders whose name starts with a dot, or that hold a .nomedia file, can't be shown.
• Favorites, your own albums, and tags exist only in this app and aren't backed up. They are deleted with the app. Your photos stay on the device.

Works on Android 11 and later, in English, Korean, Japanese, Traditional Chinese, and Spanish.
```

## 일본어

앱 이름

```text
zk-gallery
```

짧은 설명

```text
デバイスの写真を日付順のグリッド、カレンダー、地図で見るギャラリー。写真がデバイスの外に出ることはありません。
```

자세한 설명

```text
zk-gallery は、スマートフォンにある写真を見るためのギャラリーです。写真をインターネットに送りません。インターネットは地図、広告、購入だけに使います。アカウントはありません。

写真、カレンダー、アルバムの画面の上に広告が1つあります。「広告を削除」を一度購入すると消えます。

写真
• 新しい写真から順に、日ごとに分けて表示します。
• 2本の指で広げたりつまんだりして、1行に並ぶ写真の数を変えられます。
• 右側のハンドルをドラッグすると、離れた月へ移動できます。
• 写真をタップすると全画面で開きます。横にスワイプするか下の小さな写真を選んで移動し、拡大でき、下にスワイプすると閉じます。
• ファイルアプリなど、ほかのアプリでタップした写真もこのアプリで開けます。

カレンダー
• 日付ごとにその日の写真を1枚、月ごとに枚数を表示します。
• 日付をタップすると、その日に撮った写真だけを表示します。

地図
• 写真を撮影場所に置いて表示します。近い写真は1つにまとまります。
• まとまりをタップすると、その場所で撮った写真だけを表示します。
• 自分でオンにすると使えます。Google マップに接続します。

アルバム、タグ、お気に入り
• デバイスのフォルダがそのままアルバムとして表示されます。
• マイアルバムを作って写真を集められます。写真はコピーされず、アルバムを削除しても写真は残ります。
• 1枚の写真に複数のタグを付けられます。「家族/沖縄」のようにスラッシュで階層を分け、名前で検索できます。
• 星を付けた写真はお気に入りに集まります。

まとめて操作
• 長押ししたままドラッグして、複数の写真を選択できます。
• 選択した写真を共有したり、アルバムに追加したり、タグやお気に入りを付けたり、ゴミ箱に移動したりできます。

ゴミ箱
• ゴミ箱の写真を復元するか、完全に削除できます。
• 写真ごとに、完全に削除される日を表示します。

折りたたみスマートフォン
• 開くと、より多くの写真が見えます。
• 閉じた画面と開いた画面の列数を別々に記憶します。

プライバシー
• 写真を見る権限を求めます。Android 14 からは、選択した写真だけを見せることもできます。
• 撮影場所は自分でオンにしたときだけ読み取り、オフにすると削除します。デバイスの現在地は読み取りません。
• 地図を開くと、Google にはどの地域の地図を見ているかがわかります。写真と撮影場所の一覧は送りません。
• 広告は Google が表示します。写真、アルバムとタグの名前、撮影場所は広告に渡しません。興味や関心に合わせた広告は受け取りません。
• 写真は、自分で共有したときだけほかのアプリに渡されます。元のファイルのままなので、撮影場所が含まれることがあります。
• 全画面で表示している間は、スクリーンショットを撮れません。

ご確認ください
• 動画は表示しません。写真を編集する機能はありません。
• 名前がドットで始まるフォルダと .nomedia ファイルがあるフォルダの写真は表示できません。
• お気に入り、マイアルバム、タグはこのアプリの中だけにあり、バックアップされません。アプリを削除すると一緒に消えます。写真はデバイスに残ります。

Android 11 以降で使えます。日本語、英語、韓国語、中国語（繁体字）、スペイン語に対応しています。
```

## 중국어(번체)

앱 이름

```text
zk-gallery
```

짧은 설명

```text
以時間順序的格狀檢視、日曆和地圖瀏覽裝置上的相片。相片不會離開你的裝置。
```

자세한 설명

```text
zk-gallery 是用來瀏覽手機相片的圖庫。它不會透過網際網路傳送你的相片。網際網路只用於地圖、廣告和購買。沒有帳號。

相片、日曆和相簿畫面的上方有一則廣告。購買一次「移除廣告」後就會消失。

相片
• 從最新的相片開始，依日期分組顯示。
• 用兩指張開或捏合，即可變更每一列的相片數量。
• 拖曳右側的控點，即可跳到較早的月份。
• 輕觸相片即可以全螢幕開啟。左右滑動或選擇下方的小相片來切換，可以放大，向下滑動即可關閉。
• 在檔案管理等其他應用程式中輕觸的相片，也可以用這個應用程式開啟。

日曆
• 每一天顯示當天的一張相片，每個月顯示相片張數。
• 輕觸日期，即可只看當天拍攝的相片。

地圖
• 將相片顯示在拍攝地點。鄰近的相片會合併成一組。
• 輕觸一組相片，即可只看在那裡拍攝的相片。
• 需要自行開啟才能使用，並會連線到 Google 地圖。

相簿、標籤和收藏
• 裝置上的資料夾會直接顯示為相簿。
• 建立自己的相簿來整理相片。相片不會被複製，刪除相簿後相片仍會保留。
• 一張相片可以加上多個標籤。用斜線分隔層級，例如「家人/台南」，並可依名稱尋找。
• 加上星號的相片會集中在收藏。

一次處理多張相片
• 按住並拖曳，即可選取多張相片。
• 可以分享選取的相片、加入相簿、加上標籤、加入收藏，或移至垃圾桶。

垃圾桶
• 還原垃圾桶中的相片，或將其永久刪除。
• 每張相片都會顯示永久刪除的日期。

摺疊手機
• 展開後可以看到更多相片。
• 摺疊和展開的螢幕會分別記住各自的欄數。

隱私權
• 應用程式會要求查看相片的權限。從 Android 14 起，你可以只提供選取的相片。
• 只有在你開啟後才會讀取拍攝地點，關閉這項功能後就會刪除。不會讀取裝置目前的位置。
• 開啟地圖時，Google 會知道你正在查看哪個地區的地圖。相片和拍攝地點清單不會傳送。
• 廣告由 Google 顯示。相片、相簿和標籤的名稱，以及拍攝地點都不會交給廣告。應用程式會要求不根據你的興趣選擇廣告。
• 只有在你自行分享時，相片才會傳送到其他應用程式。傳送的是原始檔案，因此可能包含拍攝地點。
• 以全螢幕查看相片時，無法擷取螢幕畫面。

使用前請注意
• 不會顯示影片，也沒有編輯相片的功能。
• 名稱以點開頭的資料夾，以及含有 .nomedia 檔案的資料夾，其中的相片無法顯示。
• 收藏、我的相簿和標籤只存在於這個應用程式中，不會備份。刪除應用程式時會一併刪除。相片仍會留在裝置上。

適用於 Android 11 以上版本。支援繁體中文、英文、日文、韓文和西班牙文。
```

## 스페인어

앱 이름

```text
zk-gallery
```

짧은 설명

```text
Mira tus fotos por fecha, calendario o mapa. Nunca salen de tu dispositivo.
```

자세한 설명

```text
zk-gallery es una galería para ver las fotos de tu teléfono. No envía tus fotos por internet. Internet se usa solo para el mapa, los anuncios y las compras. No hay cuentas.

Hay un anuncio en la parte superior de las pantallas de fotos, calendario y álbumes. Compra Quitar anuncios una vez y desaparece.

Fotos
• Mira tus fotos día a día, empezando por las más recientes.
• Separa o junta dos dedos para cambiar cuántas fotos caben en una fila.
• Arrastra el control de la derecha para ir a un mes lejano.
• Toca una foto para abrirla en pantalla completa. Desliza hacia un lado o elige una de las fotos pequeñas de abajo para cambiar, amplíala, y desliza hacia abajo para cerrarla.
• También puedes abrir con esta app las fotos que tocas en otras, como un administrador de archivos.

Calendario
• Cada día muestra una de sus fotos y cada mes, cuántas tiene.
• Toca un día para ver solo las fotos de ese día.

Mapa
• Mira tus fotos en el lugar donde se tomaron. Las fotos cercanas se agrupan.
• Toca un grupo para ver solo las fotos de ese lugar.
• El mapa está desactivado hasta que tú lo activas y se conecta a Google Maps.

Álbumes, etiquetas y favoritos
• Las carpetas de tu dispositivo aparecen como álbumes.
• Crea tus propios álbumes. Las fotos no se copian y, si eliminas un álbum, sus fotos se conservan.
• Pon varias etiquetas a una foto. Usa una barra para los niveles, como familia/playa, y búscalas por nombre.
• Las fotos que marcas con la estrella se reúnen en Favoritos.

Varias fotos a la vez
• Mantén presionada una foto y arrastra para seleccionar varias.
• Compártelas, agrégalas a un álbum, ponles etiquetas, márcalas como favoritas o muévelas a la papelera.

Papelera
• Restaura las fotos de la papelera o elimínalas definitivamente.
• Cada foto muestra la fecha en que se eliminará definitivamente.

Teléfonos plegables
• Despliega el teléfono para ver más fotos a la vez.
• La pantalla plegada y la desplegada recuerdan cada una su número de columnas.

Privacidad
• La app pide permiso para ver tus fotos. A partir de Android 14 puedes mostrarle solo las fotos que elijas.
• Lee dónde se tomaron las fotos solo si lo activas, y lo elimina cuando lo desactivas. No lee dónde está ahora tu dispositivo.
• Cuando abres el mapa, Google puede saber qué zona estás viendo. No se envían tus fotos ni la lista de lugares.
• Los anuncios los muestra Google. Tus fotos, los nombres de álbumes y etiquetas y dónde se tomaron las fotos nunca se pasan a los anuncios. La app pide anuncios que no se basen en tus intereses.
• Una foto pasa a otra app solo cuando la compartes. Es el archivo original, así que puede incluir el lugar donde se tomó.
• No se puede capturar la pantalla mientras una foto está abierta en pantalla completa.

Ten en cuenta
• No se muestran videos y no hay edición de fotos.
• No se pueden mostrar las fotos de carpetas cuyo nombre empieza por un punto o que contienen un archivo .nomedia.
• Los favoritos, tus álbumes y las etiquetas existen solo en esta app y no se incluyen en copias de seguridad. Se eliminan con la app. Tus fotos siguen en el dispositivo.

Funciona con Android 11 y versiones posteriores, en español, inglés, japonés, coreano y chino tradicional.
```

## 만들 그림

그림은 [스크립트](pictures/README.md)로 만든다. 그림과 시험 사진은 레포에 넣지 않고, 대체 글은 [words.json](pictures/words.json)에 있다. 여기에는 규격과 장면을 적는다.

| 그림 | 규격 | 수 |
|---|---|---|
| 앱 아이콘 | 512×512px, 32비트 PNG(투명 포함), 1,024KB 이하 | 1 |
| 대표 그림 | 1024×500px, JPEG 나 24비트 PNG(투명 없음) | 언어마다 1 |
| 휴대폰 스크린샷 | JPEG 나 24비트 PNG(투명 없음), 한 장에 8MB 이하, 9:16. 추천 대상이 되려면 1080×1920px 이상으로 네 장 이상 | 2~8 |
| 폴더블 스크린샷(선택) | JPEG 나 PNG, 한 장에 8MB 이하, 한 변 960~3,840px. 펼친 1:1, 펼친 4:3 가로, 접은 10:16 세로가 하나씩 있어야 한다 | 3~8 |

- 아이콘은 [아이콘 규격](https://developer.android.com/distribute/google-play/resources/icon-design-specifications)도 따른다. sRGB 로, 모서리를 깎지 않은 정사각형에, 바깥 그림자 없이 만든다. 모서리와 그림자는 구글이 넣는다. `app/src/main/res/drawable/` 의 `ic_launcher_background.xml` 과 `ic_launcher_foreground.xml` 을 겹치고 108dp 가운데의 72dp 를 512px 로 만든다.
- 대표 그림의 가장자리는 잘릴 수 있으니 중요한 것을 가운데에 둔다. 기기의 모양, 순위, 가격, 「새로운」 같은 말은 넣지 않는다.
- 그림마다 140자 이하의 대체 글을 넣으라고 권한다.
- 갤럭시 폴드8 의 화면은 접으면 1248×1972, 펼치면 2448×1848 이라 10:16, 4:3 과 조금 다르다. 그대로 올리지 말고 1230×1968, 2448×1836 으로 자르거나 에뮬레이터의 「Foldable」 기기로 찍는다. 1:1 은 폴드8 로 찍을 수 없다.
- 전체 화면은 캡처를 막아 실제 기기에서는 검게 나온다. 에뮬레이터에서 AGENTS.md 의 「함정」에 있는 방법으로 풀고 찍는다.
- 만들어 쓰는 시험 사진이나 쓸 권리가 있는 사진으로 찍는다. 오너의 사진과 알아볼 수 있는 사람은 넣지 않는다.

장면은 이 순서로 한다. 언어마다 따로 찍는다.

| | 휴대폰(9:16) | 폴더블 |
|---|---|---|
| 1 | 사진의 격자와 날짜 띠, 라이트 | 펼친 4:3, 떠 있는 메뉴와 격자 |
| 2 | 달력 | 접은 10:16, 같은 격자 |
| 3 | 앨범 목록 | 펼친 1:1, 달력 |
| 4 | 여러 장을 고른 격자 | 펼친 4:3, 앨범 |
| 5 | 전체 화면 | |
| 6 | 개인정보 안내 | |
| 7 | 사진의 격자, 다크 | |
