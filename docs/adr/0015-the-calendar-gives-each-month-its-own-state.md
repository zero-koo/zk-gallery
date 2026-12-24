# 달력은 달마다 상태를 따로 내놓는다

[ADR 0003](0003-one-gradle-module-with-tested-package-boundaries.md) 은 ViewModel 이 `StateFlow` 하나로 상태를 내놓게 했다. 달력은 다르다. `CalendarViewModel.state` 는 달의 목록과 「날짜 모름」만 담고, 한 달의 날짜 칸은 `daysIn(month)` 가 달마다 다른 `StateFlow` 로 준다.

달력은 보이는 달만 읽는다. 한 달이 화면에 있는 동안만 그 달의 `StateFlow` 를 보고 있으므로, 보이는 달이 곧 읽는 달이다. 하나로 합치면 화면이 어느 달이 보이는지를 따로 알려야 하고, 한 달이 바뀔 때마다 모든 달이 다시 그려진다.

다른 화면은 그대로 하나로 둔다.
