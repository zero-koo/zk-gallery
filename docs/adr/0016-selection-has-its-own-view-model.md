# 고르기는 ViewModel 을 따로 둔다

[ADR 0003](0003-one-gradle-module-with-tested-package-boundaries.md) 은 화면마다 ViewModel 이 `StateFlow` 하나로 상태를 내놓게 했다. 격자가 있는 화면은 ViewModel 을 둘 쓴다. 사진을 읽는 것(`GridViewModel`, `DayViewModel`)과 고르기(`SelectionViewModel`)이고, 각각은 상태를 하나로 내놓는다.

고르기는 어느 격자에서나 같다. 고른 것을 남기고, 시스템에 나눠 묻고, 답을 받는 일이 사진을 어디서 읽는지와 상관없다. 화면의 ViewModel 에 넣으면 격자가 늘 때마다 같은 코드를 옮겨야 한다. 끄는 동안 고른 것이 프레임마다 바뀌는데, 하나로 합치면 그때마다 사진 목록까지 다시 내놓는다.

고른 사진 가운데 목록에 남은 것만 추리는 일은 두 상태를 함께 아는 화면이 한다(`rememberSelection`).
