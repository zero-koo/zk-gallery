# 여러 언어의 글

두 앱은 한국어, 영어, 일본어, 중국어(번체), 스페인어로 보인다. 다른 언어의 기기에서는 영어로 보이고 중국어 간체도 그렇다. 새 글은 다섯 언어를 함께 넣는다. 빠지면 검사가 실패한다.

| 언어 | 안드로이드 | iOS | 쓰는 곳 |
|---|---|---|---|
| 영어 | `values` | `en` | 나머지 모두 |
| 한국어 | `values-ko` | `ko` | 한국 |
| 일본어 | `values-ja` | `ja` | 일본 |
| 중국어(번체) | `values-b+zh+Hant` | `zh-Hant` | 대만, 홍콩, 마카오 |
| 스페인어 | `values-es` | `es` | 스페인과 중남미 |

## 용어

같은 것은 두 앱에서 같은 말로 쓴다. iOS 26.5 의 사진 앱과 안드로이드 16 의 구글 포토가 쓰는 말을 따랐다(2026-12-27). 뜻은 [CONTEXT.md](../CONTEXT.md)에 있다.

| 한국어 | 영어 | 일본어 | 중국어(번체) | 스페인어 |
|---|---|---|---|---|
| 사진 | Photos | 写真 | 相片 | Fotos |
| 달력 | Calendar | カレンダー | 日曆 | Calendario |
| 지도 | Map | 地図 | 地圖 | Mapa |
| 앨범 | Albums | アルバム | 相簿 | Álbumes |
| 내 앨범 | My albums | マイアルバム | 我的相簿 | Mis álbumes |
| 기기 앨범 | Device albums | デバイスのアルバム | 裝置相簿 | Álbumes del dispositivo |
| 표지 | Cover | カバー | 封面 | Portada |
| 태그 | Tags | タグ | 標籤 | Etiquetas |
| 합치기 | Merge | 統合 | 合併 | Combinar |
| 즐겨찾기 | Favorites | お気に入り | 收藏, iOS 는 喜好項目 | Favoritos |
| 고르기 | Select | 選択 | 選取 | Seleccionar |
| 휴지통 | Trash | ゴミ箱 | 垃圾桶 | Papelera |
| 되돌리기 | Restore | 復元 | 還原 | Restaurar |
| 완전히 지우기 | Delete permanently | 完全に削除 | 永久刪除 | Eliminar definitivamente |
| 앨범에 넣기, 빼기 | Add to, Remove from | 追加, 外す | 加入, 移除 | Agregar, Quitar |
| 찍은 곳 | Where photos were taken | 撮影場所 | 拍攝地點 | Dónde se tomaron |
| 핀 | Pin | ピン | 圖釘 | Marcador |
| 격자의 열 수 | Grid columns | グリッドの列数 | 格狀欄數 | Columnas de la cuadrícula |
| 색인 | Index | 索引 | 索引 | Índice |
| 테마 | Theme | テーマ | 主題 | Tema |
| 오류 기록 | Crash log | エラーの記録 | 錯誤記錄 | Registro de errores |
| 더보기 | More | その他 | 更多 | Más |
| 설정 | Settings | 設定 | 設定 | Configuración |
| 공유 | Share | 共有 | 分享 | Compartir |
| 광고(안드로이드) | Ads | 広告 | 廣告 | Anuncios |
| 광고 없애기(안드로이드) | Remove ads | 広告を削除 | 移除廣告 | Quitar anuncios |
| 산 것 되찾기(안드로이드) | Restore purchase | 購入を復元 | 還原購買 | Restaurar compra |

- **중국어의 즐겨찾기만 두 앱이 다르다.** iOS 의 즐겨찾기는 사진 앱의 것과 같은 것이라 그 앱의 이름을 따른다. 안드로이드의 구글 포토는 收藏 이라고 한다.
- **중국어의 사진은 相片 이다.** 구글 포토와 홍콩의 iOS 가 쓰고 대만에서도 읽힌다. 대만의 iOS 는 照片 이라고 해서, 사진 앱의 이름을 말할 때만 「照片」으로 쓴다.
- **스페인어는 한 벌이다.** 설정은 스페인에서 Ajustes, 중남미에서 Configuración 이라고 한다. 양쪽에서 읽히는 Configuración 을 쓴다. 넣기도 Añadir 대신 Agregar 를 쓴다.
- **iOS 의 복구 안내에 나오는 단추 이름은 사진 앱의 것을 그대로 옮긴다.** 홍콩은 「選擇」, 「還原」이라 대만의 이름과 함께 적는다. iOS 가 바뀌면 함께 본다.

## 말투와 표기

- 일본어는 です・ます, 중국어는 你, 스페인어는 tú 로 쓴다.
- 따옴표는 일본어와 중국어가 「」, 스페인어가 “” 다. 중국어는 숫자와 낱말 사이를 띄우고 날짜는 붙인다(「1月14日」). 일본어는 띄우지 않고, Android 14 같은 이름의 뒤만 띄운다.
- 스페인어의 장수는 `one`, `many`, `other` 를 모두 넣는다. `many` 는 백만 같은 수이고 「1.000.000 de fotos」처럼 de 가 붙는다. 일본어와 중국어는 `other` 뿐이다.
- 스페인어는 달과 요일을 소문자로 쓴다. 제목처럼 홀로 설 때만 첫 글자를 크게 쓴다. 가운뎃점으로 나눈 것(「3 fotos · Enero de 2026」)도 홀로 선 것으로 본다.
- 안드로이드의 「날짜 모름」은 일본어와 중국어에서 너비가 없는 빈칸(`\u200B`)으로 나눈다. 날짜 띠가 거기서 줄을 바꾼다. 빼면 큰 글자에서 모든 날짜가 작아진다.

번역은 원어민이 보지 않았다. 앱의 글을 바깥 번역 서비스에 보내지 않는다.
