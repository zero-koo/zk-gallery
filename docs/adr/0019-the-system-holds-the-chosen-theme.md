# 고른 테마는 액티비티의 설정으로 넣는다

기기와 다른 테마를 고르면 화면의 색뿐 아니라 시스템 막대의 아이콘, 창의 바탕, 앱이 뜨기 전의 시작 화면이 모두 따라야 한다. 이것들은 저마다 액티비티의 `Configuration` 에서 다크인지를 읽는다. 그래서 화면에 값을 넘기지 않고 그 설정을 바꾼다. `GalleryTheme()` 과 `enableEdgeToEdge()` 는 테마를 고를 수 있다는 것을 모른다.

- API 31 부터는 `UiModeManager.setApplicationNightMode` 를 쓴다. 시스템이 기억하고 시작 화면도 그 색으로 그린다. 시스템에 다시 물을 방법이 없어 고른 값은 앱에도 남기고, 앱을 켤 때마다 다시 알린다. API 30 에서 고른 뒤 안드로이드를 올려도 이어진다.
- API 30 에는 그 기능이 없다. `MainActivity` 가 `attachBaseContext` 에서 설정을 덮어쓰고, 바꾸면 스스로 다시 만든다.
- API 30 의 시작 화면은 시스템이 기기의 테마로 그린다. 앱에서 바꿀 수 없어 API 30 에서만 끈다(`windowDisablePreview`).
- 첫 화면을 그리기 전에 알아야 하므로 DataStore 가 아니라 SharedPreferences 에서 바로 읽는다.

## 고르지 않은 것

- **`GalleryTheme(darkTheme = …)` 에 값을 넘기기.** `enableEdgeToEdge` 를 부르는 곳(액티비티, 전체 화면을 닫을 때)과 창의 바탕에도 따로 넘겨야 하고, 시작 화면은 바꾸지 못한다.
- **AppCompat 의 `setDefaultNightMode`.** 같은 일을 하지만 액티비티와 테마를 AppCompat 의 것으로 바꿔야 한다.

## 따라오는 것

- 테마를 바꾸면 액티비티가 다시 만들어진다. 기기의 테마를 바꿀 때와 같고 보던 자리는 남는다.
- 안드로이드 11 에서는 앱을 누른 뒤 첫 화면이 나올 때까지 앞의 화면이 그대로 보인다.
