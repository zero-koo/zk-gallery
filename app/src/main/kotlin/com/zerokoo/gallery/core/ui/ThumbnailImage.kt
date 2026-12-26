package com.zerokoo.gallery.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.thumbnailRequest

/** 칸을 채우는 썸네일. 읽는 동안은 빈 바탕이고, 읽지 못하면 깨진 그림이다. 읽어 줄 글은 부르는 쪽이 준다. */
@Composable
fun ThumbnailImage(
    thumbnail: Thumbnail,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val loader = SingletonImageLoader.get(context)
    var broken by remember(thumbnail) { mutableStateOf(false) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        // 깨진 것은 전체 화면에 갔다 오면 다시 읽어 본다.
        key(broken && LocalIsCovered.current) {
            AsyncImage(
                imageLoader = loader,
                model = remember(thumbnail) { thumbnailRequest(context, loader, thumbnail) },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { broken = false },
                onError = { broken = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (broken) {
            Icon(painterResource(R.drawable.ic_broken_image), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
