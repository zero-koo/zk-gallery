package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagContents
import com.zerokoo.gallery.data.model.TagOnPhotos
import com.zerokoo.gallery.data.model.TagPath
import kotlinx.coroutines.flow.Flow

/** 태그는 앱 안에만 있다. 사진 파일은 고치지 않는다. */
interface TagRepository {
    /** 위의 태그 바로 뒤에 그 아래의 태그가 온다. 사진이 바뀌면 다시 보낸다. */
    fun tagsFlow(): Flow<List<Tag>>

    /** 없는 태그면 null. */
    fun contentsFlow(id: Long): Flow<TagContents?>

    /** 모든 태그와, 그 가운데 [photoIds] 에 단 것. 차례는 [tagsFlow] 와 같다. */
    fun tagsOnFlow(photoIds: Set<Long>): Flow<List<TagOnPhotos>>

    /** 없던 태그면 만들어 단다. 그 태그의 id 를 준다. */
    suspend fun tag(
        path: TagPath,
        photoIds: Set<Long>,
    ): Long

    suspend fun setTag(
        id: Long,
        photoIds: Set<Long>,
        isOn: Boolean,
    )

    /** 아래의 태그도 따라간다. 이미 있는 태그의 이름이면 둘을 합친다. 합친 것은 나눌 수 없다. */
    suspend fun rename(
        id: Long,
        to: TagPath,
    )

    /** 아래의 태그까지 지운다. 사진은 기기에 남는다. */
    suspend fun delete(id: Long)
}
