package com.zerokoo.gallery.lint

import com.android.tools.lint.checks.infrastructure.LintDetectorTest.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.checks.infrastructure.TestMode
import org.junit.Test

class BannedNetworkApisDetectorTest {
    private fun okhttpStub() =
        kotlin(
            """
            package okhttp3
            class OkHttpClient
            """.trimIndent(),
        )

    private fun javaNetStub() =
        kotlin(
            """
            package java.net
            class URL(spec: String)
            """.trimIndent(),
        )

    private fun coroutinesStub() =
        kotlin(
            """
            package kotlinx.coroutines.flow
            interface Flow<T>
            """.trimIndent(),
        )

    private fun roomStub() =
        kotlin(
            """
            package androidx.room
            annotation class Entity
            """.trimIndent(),
        )

    @Test
    fun `flags okhttp3 import`() {
        lint()
            .files(
                okhttpStub(),
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import okhttp3.OkHttpClient
                    val client = OkHttpClient()
                    """,
                ).indented(),
            ).issues(BannedNetworkApisDetector.ISSUE)
            .testModes(TestMode.DEFAULT)
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun `flags java net URL import`() {
        lint()
            .files(
                javaNetStub(),
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import java.net.URL
                    val u = URL("https://example.com")
                    """,
                ).indented(),
            ).issues(BannedNetworkApisDetector.ISSUE)
            .testModes(TestMode.DEFAULT)
            .run()
            .expectErrorCount(1)
    }

    @Test
    fun `does not flag innocuous imports`() {
        lint()
            .files(
                coroutinesStub(),
                roomStub(),
                kotlin(
                    """
                    package com.zerokoo.gallery.test
                    import kotlinx.coroutines.flow.Flow
                    import androidx.room.Entity
                    val x: Int = 42
                    """,
                ).indented(),
            ).issues(BannedNetworkApisDetector.ISSUE)
            .testModes(TestMode.DEFAULT)
            .run()
            .expectClean()
    }
}
