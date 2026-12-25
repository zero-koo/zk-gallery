package com.zerokoo.gallery.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import org.junit.Test

class ScreenRuleTest {
    private val composeRules = Regex("""androidx\.compose\.ui\.test\.(junit4\.create\w*ComposeRule|run\w*ComposeUiTest)""")

    /** Compose 의 규칙을 그대로 쓰면 때에 따라 화면이 작업 스레드에서 그려져 실패한다. */
    @Test
    fun `screen tests get their compose rule from screenRule`() {
        Konsist
            .scopeFromProject(moduleName = "app", sourceSetName = "test")
            .files
            .filterNot { it.name == "ScreenRule" }
            .assertFalse { file -> file.imports.any { it.name.matches(composeRules) } }
    }
}
