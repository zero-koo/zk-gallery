# 앱은 모듈 하나로 두고 패키지 경계를 테스트로 지킨다

혼자 만드는 v1 에 여러 Gradle 모듈은 이르다. 대신 나중에 떼어 낼 수 있게 패키지를 나누고, `:konsist:test` 가 경계를 지킨다. 검사가 없으면 경계는 PR 몇 번 만에 무너진다.

- `feature/*` 는 서로 부르지 않고, 앱 안에서는 `core`, `data/repository`, `data/model`, `R` 만 쓴다.
- `data/repository` 는 `data` 와 `core` 만 쓴다.
- `core` 는 위를 부르지 않는다.

화면은 ViewModel 이 `StateFlow` 하나로 상태를 내놓는 모양이다. 유스케이스 층은 두지 않고 저장소를 ViewModel 에 바로 넣는다. 저장소의 호출 하나가 여러 저장소를 엮을 만큼 복잡해지면 그때 더한다.
