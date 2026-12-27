package com.zerokoo.gallery.support

/** 화면을 찍을 때의 크기. 뒤에 `-notnight-420dpi` 처럼 테마와 점의 크기를 붙인다. */
const val PHONE = "ko-rKR-w411dp-h914dp"

/** 갤럭시 폴드8 의 바깥 화면. 1248x1972 를 420dpi 로 나눈 크기다. */
const val FOLDED = "ko-rKR-w475dp-h751dp"

/** 갤럭시 폴드8 의 안쪽 화면. 2448x1848 이고, 펼치면 가로가 길다. */
const val UNFOLDED = "ko-rKR-w932dp-h704dp-land"

/** 다섯 언어 가운데 글이 가장 긴 스페인어의 좁은 휴대폰. 글자를 가장 크게 해서 찍는다. */
const val SPANISH = "es-rES-w360dp-h800dp-notnight-420dpi"

/** 오른쪽에서 왼쪽으로 읽는 화면. 방향만 바꾸면 언어가 덮어쓰므로 언어도 바꾼다. */
fun String.inRtl(): String = replace("ko-rKR", "ar-rEG-ldrtl")
