package com.zerokoo.gallery.support

import android.os.Build
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell

/** 에뮬레이터의 가상 SD 카드. */
class RemovableCard private constructor(
    private val volumeId: String,
    private val name: String,
) {
    val pictures = "/storage/$name/Pictures"

    fun unmount() {
        shell("sm unmount $volumeId")
        waitUntil("카드가 빠진다") { !hasRowsOnCard() }
    }

    fun mount() {
        shell("sm mount $volumeId")
        waitUntil("카드가 붙는다") { hasRowsOnCard() }
    }

    /**
     * 실제 카드를 뽑은 것처럼 시스템의 저장소 목록에서도 없어진다. 카드의 내용이 지워져 다시 꽂을 수 없다.
     * 가상 디스크를 바꾸면 기본 저장소도 떨어졌다 붙으므로, 다음 테스트가 쓸 수 있을 때까지 기다린다.
     */
    fun pullOut() {
        if (shell("sm list-disks").isBlank()) return
        shell("sm set-virtual-disk false")
        waitUntil("카드가 뽑히고 기본 저장소가 다시 붙는다") {
            shell("sm list-disks").isBlank() && "emulated;0 mounted" in shell("sm list-volumes emulated") && !hasRowsOnCard()
        }
    }

    private fun hasRowsOnCard() =
        "volume_name=${name.lowercase()}" in shell("content query --uri ${OtherAppPhoto.IMAGES} --projection volume_name")

    companion object {
        fun create(): RemovableCard {
            // 디스크를 새로 나누면 내용이 지워진다. 실제 카드를 건드리지 않는다.
            check(Build.HARDWARE in setOf("ranchu", "goldfish")) { "에뮬레이터에서만 돌린다" }
            check(shell("sm list-disks").isBlank()) { "이미 다른 디스크가 있다" }
            shell("sm set-virtual-disk true")
            waitUntil("가상 디스크가 생긴다") { shell("sm list-disks").isNotBlank() }
            shell("sm partition ${shell("sm list-disks").trim()} public")
            waitUntil("새 카드가 붙는다") { mountedVolumes().isNotEmpty() }
            val (id, name) = mountedVolumes().single()
            return RemovableCard(id, name)
        }

        /** `sm` 의 줄은 `public:7,337 mounted 6BED-0BFC` 꼴이다. */
        private fun mountedVolumes(): List<Pair<String, String>> =
            shell("sm list-volumes public")
                .lines()
                .map { it.trim().split(" ") }
                .filter { it.size == 3 && it[1] == "mounted" }
                .map { it[0] to it[2] }

        private fun waitUntil(
            what: String,
            condition: () -> Boolean,
        ) {
            val deadline = System.nanoTime() + 30_000_000_000L
            while (!condition()) {
                check(System.nanoTime() < deadline) { "30초 안에 되지 않았다: $what" }
                Thread.sleep(200L)
            }
        }
    }
}
