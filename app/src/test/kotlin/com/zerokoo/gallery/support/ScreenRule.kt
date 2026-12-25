package com.zerokoo.gallery.support

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.test.StandardTestDispatcher

/**
 * 화면 테스트의 규칙. Compose 가 기본으로 쓰는 `UnconfinedTestDispatcher` 는 상태를 바꾼 스레드에서 코루틴을 이어 간다.
 * ViewModel 의 상태는 작업 스레드에서 바뀌므로, 그때 메인 스레드가 테스트의 시계를 넘기면 화면까지 작업 스레드에서 그려져
 * `CalledFromWrongThreadException` 이 난다. 앱처럼 메인 스레드로 옮겨 이어 간다.
 */
fun screenRule() = createAndroidComposeRule<ComponentActivity>(StandardTestDispatcher())
