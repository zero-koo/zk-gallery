package com.zerokoo.gallery.data.repository

import android.content.Context
import com.zerokoo.gallery.data.model.Library
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class LicenseRepositoryImpl(
    private val context: Context,
) : LicenseRepository {
    override suspend fun libraries(): List<Library> =
        withContext(Dispatchers.IO) {
            val artifacts = JSONArray(read(ARTIFACTS))
            List(artifacts.length(), artifacts::getJSONObject)
                .map { artifact ->
                    val coordinates = "${artifact.getString("groupId")}:${artifact.getString("artifactId")}"
                    Library(artifact.optString("name").ifEmpty { coordinates }, coordinates, artifact.getString("version"))
                }
                // 멀티플랫폼 라이브러리는 같은 이름으로 공통과 안드로이드의 것이 따로 있다.
                .distinctBy { it.name to it.coordinates.substringBefore(':') }
                .sortedBy { it.name.lowercase() }
        }

    override suspend fun licenseText(): List<String> =
        withContext(Dispatchers.IO) {
            LICENSES.flatMap { read(it).trim().split(BLANK_LINES) }
        }

    private fun read(asset: String): String =
        context.assets
            .open(asset)
            .bufferedReader()
            .use { it.readText() }

    private companion object {
        /** Licensee 플러그인이 빌드할 때 넣는다. */
        const val ARTIFACTS = "app/cash/licensee/artifacts.json"

        val BLANK_LINES = Regex("""\n\s*\n""")

        /** 날짜의 숫자는 Barlow 글꼴이다. DataStore 는 protobuf 를 이름만 바꿔 품고 있다. POM 에는 적지 않아 [ARTIFACTS] 에 나오지 않는다. 구글 지도와 광고, 결제도 여러 라이브러리를 품고 있다. */
        val LICENSES =
            listOf("apache-2.0", "protobuf", "barlow-ofl", "google-play-services", "google-ads-and-billing").map { "licenses/$it.txt" }
    }
}
