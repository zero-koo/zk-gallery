# 테스트는 JUnit 4 로, 화면 그림은 Roborazzi 로 쓴다

Compose 의 테스트 규칙과 기기 테스트의 실행기가 JUnit 4 만 받는다. JUnit 5 를 함께 두면 실행기가 둘이 되므로 쓰지 않는다. Kotest 는 단언과 속성 테스트만 쓰고 실행기는 쓰지 않는다.

화면 그림은 Paparazzi 대신 Roborazzi 로 찍는다(D20). Robolectric 위에서 돌아 다른 단위 테스트와 같은 곳에서 Compose 를 그린다. 맥에서 찍은 그림이 CI 의 리눅스에서 그대로 맞는 것을 확인했다.
