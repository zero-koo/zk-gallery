package com.zerokoo.gallery.measure

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith

/** 재는 것이 아니라 준비다. measure.sh 가 `-e photos 20000` 이나 `-e rows 50000` 으로 부른다. */
@RunWith(AndroidJUnit4::class)
class MakePhotos {

    @Test
    fun fill() {
        val arguments = InstrumentationRegistry.getArguments()
        arguments.getString("photos")?.let { PhotoLibrary.fill(it.toInt()) }
        arguments.getString("rows")?.let { PhotoLibrary.fillRows(it.toInt()) }
    }
}
