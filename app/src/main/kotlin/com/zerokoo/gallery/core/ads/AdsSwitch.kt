package com.zerokoo.gallery.core.ads

import com.zerokoo.gallery.BuildConfig

/** 광고를 켜고 만든 앱인지. 상수여야 켜지 않은 릴리스에서 R8 이 광고 SDK 를 지운다. See docs/adr/0034. */
const val HAS_ADS = BuildConfig.HAS_ADS
