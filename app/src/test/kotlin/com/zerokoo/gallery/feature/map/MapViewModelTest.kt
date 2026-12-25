package com.zerokoo.gallery.feature.map

import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.support.FakePlaces
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val places = FakePlaces(CITY)
    private val saved = SavedStateHandle()
    private val world = MapArea(-90.0, -180.0, 90.0, 180.0)

    @Before fun main() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun noMain() = Dispatchers.resetMain()

    private fun test(block: suspend CoroutineScope.(MapViewModel) -> Unit) = runBlocking { block(MapViewModel(saved, places, CHRISTMAS)) }

    private suspend fun MapViewModel.shows(expected: (MapUiState) -> Boolean) = state.first { it != null && expected(it) }!!

    @Test fun `지도를 움직이기 전에도 장수와 보일 영역을 안다`() =
        test { model ->
            val state = model.shows { true }
            state.photoCount shouldBe 523
            state.everywhere shouldBe places.clusters.value.area()
            state.pins.shouldBeNull()
        }

    @Test fun `읽기 시작한 때에는 찍은 곳이 없다고 하지 않는다`() =
        runBlocking<Unit> {
            val empty = FakePlaces().apply { percent.value = 0 }
            val model = MapViewModel(saved, empty, CHRISTMAS)
            model.state
                .filterNotNull()
                .first()
                .percent shouldBe 0
        }

    @Test fun `키우고 줄이면 핀이 나뉘고 합쳐진다`() =
        test { model ->
            model.onMove(Viewport(world, level = 13))
            model.shows { it.pins != null }.pins!!.shown shouldHaveSize 6
            model.onMove(Viewport(world, level = 3))
            model
                .shows { it.pins?.level == 3 }
                .pins!!
                .shown
                .single()
                .count shouldBe 523
        }

    @Test fun `보이는 곳의 핀만 준다`() =
        test { model ->
            model.onMove(Viewport(MapArea(11.99, -30.01, 12.01, -29.99), level = 13))
            model
                .shows { it.pins != null }
                .pins!!
                .shown
                .single()
                .count shouldBe 214
        }

    @Test fun `고른 묶음의 장수와 날짜를 알리고, 프로세스가 죽었다 살아나도 고른 채다`() =
        test { model ->
            model.onMove(Viewport(world, level = 13))
            val pin =
                model
                    .shows { it.pins != null }
                    .pins!!
                    .shown
                    .single { it.count == 28 }
            model.select(pin)
            val selected = model.shows { it.selected != null }.selected!!
            selected.photos shouldHaveSize 28
            selected.days shouldBe (selected.today to selected.today)

            val again = MapViewModel(saved, places, CHRISTMAS)
            again.onMove(Viewport(world, level = 13))
            again.shows { it.selected != null }.selected!!.key shouldBe selected.key

            again.unselect()
            again.shows { it.selected == null }
        }

    @Test fun `고른 묶음의 사진을 모두 지우면 고른 것이 풀린다`() =
        test { model ->
            model.onMove(Viewport(world, level = 13))
            model.select(
                model
                    .shows { it.pins != null }
                    .pins!!
                    .shown
                    .single { it.count == 1 },
            )
            model.shows { it.selected != null }
            places.clusters.value = PlaceClusters(CITY.dropLast(1))
            model.shows { it.photoCount == 522 }.selected.shouldBeNull()
        }
}
