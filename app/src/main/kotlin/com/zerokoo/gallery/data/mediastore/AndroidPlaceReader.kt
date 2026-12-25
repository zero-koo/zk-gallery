package com.zerokoo.gallery.data.mediastore

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.media.ExifInterface
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.PermissionChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

class AndroidPlaceReader(
    private val context: Context,
) : PlaceReader {
    /** MediaStore 는 권한이 있어도 app-op 이 막혀 있으면 원본을 주지 않는다. 그래서 둘 다 본다. */
    override fun isPermitted(): Boolean =
        PermissionChecker.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION) == PermissionChecker.PERMISSION_GRANTED

    override suspend fun read(mediaStoreId: Long): PlaceReading =
        withContext(Dispatchers.IO) {
            try {
                open(mediaStoreId).use(::placeIn)
            } catch (_: UnsupportedOperationException) {
                PlaceReading.NotPermitted
            } catch (_: IOException) {
                PlaceReading.Unreadable
            } catch (_: RuntimeException) {
                PlaceReading.Unreadable // 일부 허용에서 빠진 사진, 빠진 저장소의 사진. 하나가 던져도 나머지는 읽는다.
            }
        }

    /**
     * 그냥 열면 권한이 없을 때 곳을 가린 사본이 와서, 곳이 없는 사진과 가릴 수 없다.
     * 원본을 달라고 하면 MediaStore 가 [UnsupportedOperationException] 으로 거절한다.
     */
    private fun open(mediaStoreId: Long): ParcelFileDescriptor {
        val photo = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaStoreId)
        return context.contentResolver.openFileDescriptor(MediaStore.setRequireOriginal(photo), "r") ?: throw FileNotFoundException()
    }

    private fun placeIn(file: ParcelFileDescriptor): PlaceReading {
        val exif =
            try {
                ExifInterface(file.fileDescriptor)
            } catch (_: RuntimeException) {
                return PlaceReading.Unreadable // 형식마다 다른 예외를 던진다.
            } catch (_: OutOfMemoryError) {
                return PlaceReading.Unreadable // 깨진 파일이 적은 길이만큼 배열을 잡으려 했다.
            }
        val place =
            exifPlace(
                exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE),
                exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF),
                exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE),
                exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF),
            )
        return if (place == null) PlaceReading.NoPlace else PlaceReading.Found(place)
    }
}
