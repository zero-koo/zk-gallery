package com.zerokoo.gallery.data.model

/** 광고를 없앴는지. */
enum class AdFree {
    /** 이번에 켠 뒤로 구글 플레이가 아직 답하지 않았다. 샀을 수도 있어 광고를 부르지 않는다. */
    Unchecked,
    NotOwned,

    /** 편의점에서 내는 것처럼 결제가 끝나지 않았다. 아직 산 것이 아니다. */
    Pending,
    Owned,

    /** 광고를 켜지 않고 만든 앱이다. 없앨 광고도, 살 것도 없다. */
    NoAds,
    ;

    /** 광고의 자리를 비울지. */
    val leavesAdSpace get() = this != Owned && this != NoAds

    /** 답을 모를 때도 살 수 있다. 이미 샀으면 구글 플레이가 그렇다고 답한다. */
    val canBuy get() = this == Unchecked || this == NotOwned
}

enum class AdFreeNotice { Owned, Pending, NotFound, NoAnswer, NotSold }
