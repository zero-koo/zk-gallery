package com.zerokoo.gallery.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/** 앱 밖에서 도는 `:e2e` 의 테스트가 이 안의 `testTag` 로 요소를 찾게 한다. 따로 뜨는 창은 바깥의 것을 물려받지 않아 창마다 붙인다. */
fun Modifier.showTagsToOtherApps() = semantics { testTagsAsResourceId = true }
