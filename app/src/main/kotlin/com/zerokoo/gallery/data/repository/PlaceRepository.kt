package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlacedPhoto
import kotlinx.coroutines.flow.Flow

/** 사진의 찍은 곳. 사용자가 켜기 전에는 읽지 않고, 끄거나 권한이 꺼지면 모두 지운다(docs/adr/0022). */
interface PlaceRepository {
    val isOn: Flow<Boolean>

    /** 찍은 곳을 읽는 동안 0 에서 100. 그 밖에는 null. */
    val percent: Flow<Int?>

    /** 안드로이드는 권한이 바뀐 것을 알려 주지 않으니 화면이 앞으로 올 때마다 묻는다. */
    fun isPermitted(): Boolean

    /** 켜고 뒤에서 읽기 시작한다. 권한이 없으면 거짓이다. */
    suspend fun turnOn(): Boolean

    /** 읽기를 멈추고 읽어 둔 곳을 모두 지운다. */
    suspend fun turnOff()

    /** [area] 에서 찍은 사진. 순서는 없다. 읽는 동안에도 읽은 만큼 늘어난다. */
    fun photosIn(area: MapArea): Flow<List<PlacedPhoto>>
}
