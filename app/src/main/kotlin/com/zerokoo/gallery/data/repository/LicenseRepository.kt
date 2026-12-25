package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.Library

interface LicenseRepository {
    /** 이름 순서대로. */
    suspend fun libraries(): List<Library>

    /** 라이브러리가 쓰는 라이선스들의 전문. */
    suspend fun licenseText(): String
}
