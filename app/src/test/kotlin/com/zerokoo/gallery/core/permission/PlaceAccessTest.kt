package com.zerokoo.gallery.core.permission

import io.kotest.matchers.shouldBe
import org.junit.Test

class PlaceAccessTest {

    @Test fun `창 없이 권한이 생겨도 시작을 누르기 전에는 꺼져 있다`() {
        placeAccess(isOn = false, isPermitted = true, refused = false) shouldBe PlaceAccess.Off
    }

    @Test fun `켠 뒤에 권한이 꺼지면 다시 까닭을 보인다`() {
        placeAccess(isOn = true, isPermitted = true, refused = false) shouldBe PlaceAccess.On
        placeAccess(isOn = true, isPermitted = false, refused = false) shouldBe PlaceAccess.Off
    }

    @Test fun `거절한 뒤 설정에서 허락하면 다시 시작을 누를 수 있다`() {
        placeAccess(isOn = false, isPermitted = false, refused = true) shouldBe PlaceAccess.Refused
        placeAccess(isOn = false, isPermitted = true, refused = true) shouldBe PlaceAccess.Off
    }
}
