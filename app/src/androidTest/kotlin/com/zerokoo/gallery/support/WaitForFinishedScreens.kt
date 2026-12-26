package com.zerokoo.gallery.support

import androidx.test.platform.app.InstrumentationRegistry
import org.junit.runner.Description
import org.junit.runner.notification.RunListener

/**
 * AndroidX 는 테스트마다 앞 테스트가 남긴 액티비티를 끝내라고 메인 스레드에 맡기지만, 기다리는 것은 처음 한 번뿐이다
 * (`ActivityFinisherRunListener` 가 한 번 쓰는 래치를 다시 쓴다. runner 1.7.0 도 같다). 늦게 끝내면 새 테스트가 연 사진을 옛
 * 액티비티가 받은 채로 사라진다. 맡긴 일은 차례대로 돌므로, 빈 일을 하나 더 맡기고 기다리면 옛 액티비티는 끝나는 중이라
 * 새 사진을 받지 않는다. `META-INF/services` 에 적혀 있어 러너가 스스로 찾는다.
 */
class WaitForFinishedScreens : RunListener() {
    override fun testStarted(description: Description) = InstrumentationRegistry.getInstrumentation().runOnMainSync {}
}
