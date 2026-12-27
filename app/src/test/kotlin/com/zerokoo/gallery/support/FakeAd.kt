package com.zerokoo.gallery.support

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.zerokoo.gallery.core.ads.AdCanvas

/** 구글의 광고 대신 놓는 그림. 광고는 앱의 색을 따르지 않으므로 다크에서도 밝다. */
val FakeAd: AdCanvas = { slot, shown, modifier ->
    Box(modifier.then(if (shown) Modifier.background(Color(0xFFFFF3C4)) else Modifier), Alignment.Center) {
        if (shown) Text("시험 광고 ${slot.width.value.toInt()}x${slot.height.value.toInt()}", color = Color.Black)
    }
}
