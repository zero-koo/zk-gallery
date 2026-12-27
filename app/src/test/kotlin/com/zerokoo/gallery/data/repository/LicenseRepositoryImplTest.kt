package com.zerokoo.gallery.data.repository

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

/** 빌드가 넣은 목록을 그대로 읽는다. */
@RunWith(AndroidJUnit4::class)
class LicenseRepositoryImplTest {
    private val licenses = LicenseRepositoryImpl(ApplicationProvider.getApplicationContext())

    @Test fun `앱에 든 라이브러리가 겹치지 않게 나온다`() =
        runTest {
            val coordinates = licenses.libraries().map { it.coordinates }
            coordinates.shouldBeUnique()
            coordinates shouldContainAll
                listOf(
                    "androidx.compose.ui:ui",
                    "androidx.room:room-runtime",
                    "com.google.dagger:hilt-android",
                    "io.coil-kt.coil3:coil-core",
                    "org.jetbrains.kotlin:kotlin-stdlib",
                )
        }

    @Test fun `라이선스는 처음부터 끝까지 있다`() =
        runTest {
            val text = licenses.licenseText().joinToString("\n\n")
            text shouldContain "Version 2.0, January 2004"
            text shouldContain "9. Accepting Warranty or Additional Liability."
            text shouldContain "END OF TERMS AND CONDITIONS"
            text shouldContain "Copyright 2008 Google Inc."
            text shouldContain "covered by the above license."
            text shouldContain "The Barlow Project Authors"
            text shouldContain "OTHER DEALINGS IN THE FONT SOFTWARE."
            text shouldContain "https://developer.android.com/studio/terms.html"
            text shouldContain "Copyright (c) 2008 Kohsuke Kawaguchi and codehaus.org."
            text shouldContain "Copyright (c) 2007-2009, JSR305 expert group"
            text shouldContain "Google Mobile Ads SDK, Google Play Billing Library"
            text shouldContain "The Chromium Authors"
        }
}
