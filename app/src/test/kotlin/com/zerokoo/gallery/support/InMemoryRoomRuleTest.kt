package com.zerokoo.gallery.support

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class InMemoryRoomRuleTest {
    @Test
    fun `a read still going when the test ends is finished before the database closes`() {
        val room = InMemoryRoomRule()
        val opened = CountDownLatch(1)
        val reading =
            FutureTask {
                room.db.query("SELECT 7", null).use { row ->
                    opened.countDown()
                    // 테스트가 끝나 규칙이 데이터베이스를 닫으러 갈 틈을 준다.
                    Thread.sleep(200L)
                    row.moveToFirst()
                    row.getInt(0)
                }
            }
        val test =
            object : Statement() {
                override fun evaluate() {
                    room.db.queryExecutor.execute(reading)
                    opened.await(5, TimeUnit.SECONDS) shouldBe true
                }
            }

        room.apply(test, Description.EMPTY).evaluate()

        reading.get() shouldBe 7
    }
}
