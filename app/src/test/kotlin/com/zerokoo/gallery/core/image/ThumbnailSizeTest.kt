package com.zerokoo.gallery.core.image

import io.kotest.matchers.shouldBe
import org.junit.Test

class ThumbnailSizeTest {
    @Test fun `칸보다 작지 않은 가장 작은 크기를 고르고, 조금 모자란 것은 받아들인다`() {
        listOf(178, 225, 226, 357, 451, 452, 539, 1_000, 1_400).associateWith { ThumbnailSize.forCell(it).px } shouldBe
            mapOf(
                178 to 192,
                225 to 192,
                226 to 384,
                357 to 384,
                451 to 384,
                452 to 768,
                539 to 768,
                1_000 to 1152,
                1_400 to 1152,
            )
    }
}
