package com.zerokoo.gallery.data.model

/** 「광고 없애기」를 샀는지. */
enum class AdFree {
    /** 이번에 켠 뒤로 구글 플레이가 아직 답하지 않았다. 샀을 수도 있어 광고를 부르지 않는다. */
    Unchecked,
    NotOwned,

    /** 편의점에서 내는 것처럼 결제가 끝나지 않았다. 아직 산 것이 아니다. */
    Pending,
    Owned,
}

/** 사거나 되찾으려고 한 뒤에 알릴 일. */
enum class AdFreeNotice { Owned, Pending, NotFound, NoAnswer, NotSold }
