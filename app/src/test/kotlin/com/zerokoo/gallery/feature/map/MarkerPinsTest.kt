package com.zerokoo.gallery.feature.map

import android.graphics.Point
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.placed
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

private const val LEVEL = 14
private const val LATITUDE = 8.0
private const val LONGITUDE = -35.0

/** 1px 이 1dp 인 화면. [LEVEL] 에서 경도와 위도 1dp 의 크기다. */
private const val EAST = 360 / (256.0 * (1 shl LEVEL))
private const val NORTH = EAST * 0.990268

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w932dp-h704dp-160dpi")
class MarkerPinsTest {
    @get:Rule
    val photos = DrawnPhotos()

    private val markers = mutableListOf<Marker>()
    private val onMarker = slot<GoogleMap.OnMarkerClickListener>()
    private val onMap = slot<GoogleMap.OnMapClickListener>()
    private val picked = mutableListOf<Int>()

    /** 지도의 가운데(500, 300)에 [LATITUDE], [LONGITUDE] 가 온다. */
    private val map =
        mockk<GoogleMap> {
            every { setOnMarkerClickListener(capture(onMarker)) } just runs
            every { setOnMapClickListener(capture(onMap)) } just runs
            every { addMarker(any()) } answers { marker(firstArg<MarkerOptions>().position).also(markers::add) }
            every { projection.toScreenLocation(any()) } answers {
                val at = firstArg<LatLng>()
                Point(500 + ((at.longitude - LONGITUDE) / EAST).roundToInt(), 300 - ((at.latitude - LATITUDE) / NORTH).roundToInt())
            }
        }

    private fun marker(at: LatLng): Marker {
        var tag: Any? = null
        var place = at
        var z = 0f
        return mockk(relaxed = true) {
            every { this@mockk.tag = any() } answers { tag = firstArg() }
            every { this@mockk.tag } answers { tag }
            every { position = any() } answers { place = firstArg() }
            every { position } answers { place }
            every { zIndex = any() } answers { z = firstArg() }
            every { zIndex } answers { z }
        }
    }

    @Before fun icons() {
        mockkStatic(BitmapDescriptorFactory::class)
        every { BitmapDescriptorFactory.fromBitmap(any()) } returns mockk()
    }

    @After fun noIcons() = unmockkStatic(BitmapDescriptorFactory::class)

    private fun spot(
        ids: IntRange,
        east: Int,
        north: Int,
    ): List<PlacedPhoto> = ids.map { placed(it.toLong(), LATITUDE + north * NORTH, LONGITUDE + east * EAST) }

    /** 10장 핀은 가운데가 북쪽으로 옮겨 가 (500, 261) 을, 한 장 핀은 그 뒤의 (500, 218) 을 가리킨다. */
    private val close = PlaceClusters(spot(1..4, 0, 0) + spot(5..7, -42, 65) + spot(8..10, 42, 65) + spot(11..11, 0, 82))

    private fun test(
        places: PlaceClusters = close,
        block: suspend (MarkerPins) -> Unit,
    ) = runBlocking {
        val pins =
            MarkerPins(
                map = map,
                pictures = PinPictures(ApplicationProvider.getApplicationContext()) { "$it" },
                scope = this,
                describe = { "${it.count}" },
                onPick = { picked += it.count },
                onPickNothing = { picked += 0 },
            )
        pins.show(places.at(LEVEL), selectedPhotoId = null)
        block(pins)
    }

    private fun PlaceClusters.at(level: Int) = Pins(this, level, within(area()!!, level))

    /** 구글 지도는 누른 곳 둘레의 핀 가운데 `zIndex` 가 가장 높은 것을 알린다. */
    private fun googlePicksTheTopmost() = onMarker.captured.onMarkerClick(markers.maxBy { it.zIndex })

    @Test fun `큰 핀에 가까운 작은 핀을 누르면 작은 핀이 골라진다`() =
        test { pins ->
            pins.touch(500, 172)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(1)
        }

    @Test fun `두 핀이 겹친 곳을 누르면 위에 보이는 핀이 골라진다`() =
        test { pins ->
            pins.touch(500, 205)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(10)
        }

    @Test fun `핀에서 조금 벗어나 누르면 가장 가까운 핀이 골라진다`() =
        test { pins ->
            pins.touch(500, 140)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(1)
        }

    @Test fun `큰 핀의 네모 안이라도 작은 핀에 가까우면 작은 핀이 골라진다`() =
        test { pins ->
            // 10장 핀의 물방울에서는 17px, 한 장 핀에서는 5px 떨어졌다.
            pins.touch(531, 174)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(1)
        }

    @Test fun `지도를 끈 손은 잊고, 낭독기로 누르면 그 핀이 골라진다`() =
        test { pins ->
            pins.touch(500, 172)
            pins.forgetTouch()
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(10)
        }

    @Test fun `빈 곳을 누르면 아무것도 고르지 않는다`() =
        test { pins ->
            pins.touch(100, 600)
            onMap.captured.onMapClick(LatLng(0.0, 0.0))
            picked shouldContainExactly listOf(0)
        }

    @Test fun `누르는 사이 핀이 합쳐지면 합쳐진 묶음이 골라진다`() =
        test { pins ->
            pins.touch(500, 172)
            pins.show(close.at(LEVEL - 1), selectedPhotoId = null)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(11)
        }

    @Test fun `합쳐지러 가는 핀을 누르면 옆의 핀이 아니라 합쳐진 묶음이 골라진다`() {
        val row = PlaceClusters(spot(1..3, 0, 0) + spot(4..4, 100, 0) + spot(5..6, 185, 0))
        test(row) { pins ->
            pins.show(row.at(LEVEL - 1), selectedPhotoId = null)
            pins.touch(600, 260)
            googlePicksTheTopmost()
            picked shouldContainExactly listOf(4)
        }
    }

    @Test fun `다른 핀을 고르거나 판을 닫으면 앞의 핀이 큰 핀 아래로 돌아간다`() =
        test { pins ->
            val (big, small) = close.at(LEVEL).shown.map { it.cover.mediaStoreId }

            fun top() = markers.maxBy { it.zIndex }.tag
            pins.show(close.at(LEVEL), selectedPhotoId = small)
            top() shouldBe small
            pins.show(close.at(LEVEL), selectedPhotoId = big)
            top() shouldBe big
            pins.show(close.at(LEVEL), selectedPhotoId = small)
            pins.show(close.at(LEVEL), selectedPhotoId = null)
            top() shouldBe big
        }
}
