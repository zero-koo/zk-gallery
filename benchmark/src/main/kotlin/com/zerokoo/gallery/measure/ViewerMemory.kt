package com.zerokoo.gallery.measure

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * G8. 사진을 눌러 전체 화면을 열고 넘기는 내내 앱의 몫(PSS)을 읽어 되풀이마다의 최고치를 적는다.
 * `--local` 이 없으면 읽을 때마다 앱에 GC 를 시켜, 쌓여 있던 것이 치워진 뒤의 작은 값이 나온다.
 * 읽는 동안 앱이 잠깐씩 멈추므로 프레임과 함께 재지 않는다.
 * 에뮬레이터는 그림이 쓰는 Graphics 를 0 으로 알린다. 그래서 그리는 쪽(HWUI)이 스스로 센 GPU 메모리도 함께 적는다.
 */
@RunWith(AndroidJUnit4::class)
class ViewerMemory {
    @Test
    fun peak() = measurePeak { repeat(FLINGS) { fling(Direction.RIGHT) } }

    /** 사진 띠를 튕겨 한 번에 여러 장을 지나간다. */
    @Test
    fun peakOverStrip() =
        measurePeak {
            repeat(FLINGS) {
                val strip = find(By.desc(text("filmstrip"))).visibleBounds
                checkGalleryInFront()
                device.swipe(strip.right - strip.width() / 5, strip.centerY(), strip.left + strip.width() / 5, strip.centerY(), FLING_STEPS)
                Thread.sleep(800)
            }
        }

    @Suppress("DEPRECATION") // measure.sh 의 OUT 이 이 폴더다. 함께 바꾼다.
    private fun measurePeak(turn: () -> Unit) {
        val file =
            File(
                InstrumentationRegistry
                    .getInstrumentation()
                    .context.externalMediaDirs
                    .first(),
                "memory.csv",
            )
        file.writeText("pssKb,graphicsKb,nativeKb,javaKb,atMs,samples,hwuiKb,windowKb\n")
        repeat(10) {
            device.executeShellCommand("am force-stop $GALLERY")
            grantPhotos()
            device.executeShellCommand("am start -W -n $GALLERY/com.zerokoo.gallery.app.MainActivity")
            find(By.desc(photo()))
            val (samples, drawn) =
                whileReadingMemory {
                    openViewer()
                    val hwuiKb = readHwuiKb()
                    turn()
                    hwuiKb to readWindowKb()
                }
            val peak = samples.maxBy(Memory::pssKb)
            file.appendText(
                "${peak.pssKb},${peak.graphicsKb},${peak.nativeKb},${peak.javaKb},${peak.atMs},${samples.size}," +
                    "${drawn.first},${drawn.second}\n",
            )
        }
    }

    private data class Memory(
        val pssKb: Int,
        val graphicsKb: Int,
        val nativeKb: Int,
        val javaKb: Int,
        val atMs: Int,
    )

    private fun <T> whileReadingMemory(block: () -> T): Pair<List<Memory>, T> {
        val samples = mutableListOf<Memory>()
        val done = AtomicBoolean()
        val start = SystemClock.elapsedRealtime()
        val reader = thread { while (!done.get()) samples += readMemory(start) }
        val result = block()
        done.set(true)
        reader.join()
        return samples to result
    }

    private fun readMemory(start: Long): Memory {
        val atMs = (SystemClock.elapsedRealtime() - start).toInt()
        val summary = device.executeShellCommand("dumpsys meminfo --local $GALLERY").substringAfter("App Summary")

        fun kb(name: String) = checkNotNull(Regex("""$name:\s+(\d+)""").find(summary)) { "$name 이 없다:\n$summary" }.groupValues[1].toInt()
        return Memory(kb("TOTAL PSS"), kb("Graphics"), kb("Native Heap"), kb("Java Heap"), atMs)
    }

    private fun gfxinfo() = device.executeShellCommand("dumpsys gfxinfo $GALLERY")

    /** 다 쓴 그림은 10초쯤 뒤에 버려지므로 연 바로 뒤에 읽는다. */
    private fun readHwuiKb(): Long {
        val bytes = checkNotNull(Regex("""Total GPU memory usage:\s+(\d+) bytes""").find(gfxinfo())) { "GPU 메모리가 없다" }
        return bytes.groupValues[1].toLong() / 1024
    }

    /** 창의 버퍼. 화면의 크기와 시스템이 정한다. 에뮬레이터는 크기를 알리지 않아 0 이다. */
    private fun readWindowKb(): Int =
        Regex("""\|\s*([\d.]+) KiB \|.*\| VRI\[""").findAll(gfxinfo()).sumOf { it.groupValues[1].toDouble() }.toInt()
}
