package com.zerokoo.gallery.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.Test

class ScreenRouteTest {
    /** Navigation 의 것을 그대로 쓰면 화면이 바뀌는 동안 떠나는 화면이 누름을 받는다. */
    @Test
    fun `the screens of the app are placed with screen`() {
        Konsist
            .scopeFromProject(moduleName = "app", sourceSetName = "main")
            .files
            .filter { it.name == "GalleryApp" }
            .also { check(it.size == 1) { "GalleryApp 을 찾지 못했다: $it" } }
            .assertFalse { file -> file.hasImport { it.name == "androidx.navigation.compose.composable" } }
    }
}
