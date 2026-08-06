package com.gad57.anihub.ui.player

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.gad57.anihub.data.remote.parser.Episode
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlayerViewModelTest {

    private lateinit var viewModel: PlayerViewModel

    // ==========================================
    // 🏭 ФАБРИКА: создаёт Episode, подставляя дефолты
    //    Передаём только то, что важно в конкретном тесте
    // ==========================================
    private fun makeEpisode(
        id: String = "1",
        number: Int = 1,
        title: String? = "Серия $number",
        videoUrl: String? = null,
        videoUrl480: String? = null,
        videoUrl720: String? = null,
        videoUrl1080: String? = null
    ) = Episode(
        id = id,
        number = number,
        title = title,
        videoUrl = videoUrl,
        videoUrl480 = videoUrl480,
        videoUrl720 = videoUrl720,
        videoUrl1080 = videoUrl1080
    )

    private val episodes = listOf(
        makeEpisode(id = "e1", number = 1),
        makeEpisode(id = "e2", number = 2),
        makeEpisode(id = "e3", number = 3)
    )

    @Before
    fun setup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        viewModel = PlayerViewModel(app)
        viewModel.setEpisodes("anime_1", "Тестовое аниме", episodes, 0)
    }

    // ==========================================
    // 🧪 ПЕРЕКЛЮЧЕНИЕ СЕРИЙ (тот самый баг)
    // ==========================================

    @Test
    fun `nextEpisode увеличивает индекс когда не последняя`() {
        val result = viewModel.nextEpisode()

        assertTrue(result)
        assertEquals(1, viewModel.currentEpisodeIndex)
    }

    @Test
    fun `nextEpisode возвращает false на последней серии`() {
        viewModel.setEpisodes("anime_1", "Тест", episodes, 2)

        val result = viewModel.nextEpisode()

        assertFalse(result)
        assertEquals(2, viewModel.currentEpisodeIndex)
    }

    @Test
    fun `previousEpisode уменьшает индекс когда не первая`() {
        viewModel.setEpisodes("anime_1", "Тест", episodes, 2)

        val result = viewModel.previousEpisode()

        assertTrue(result)
        assertEquals(1, viewModel.currentEpisodeIndex)
    }

    @Test
    fun `previousEpisode возвращает false на первой серии`() {
        val result = viewModel.previousEpisode()

        assertFalse(result)
        assertEquals(0, viewModel.currentEpisodeIndex)
    }

    @Test
    fun `getCurrentEpisode возвращает текущую серию`() {
        viewModel.setEpisodes("anime_1", "Тест", episodes, 1)

        val current = viewModel.getCurrentEpisode()

        assertEquals("e2", current?.id)
        assertEquals(2, current?.number)
    }

    // ==========================================
    // 🧪 КАРТА КАЧЕСТВ
    // ==========================================

    @Test
    fun `getCurrentQualityMap возвращает все доступные качества`() {
        val ep = makeEpisode(
            videoUrl480 = "http://test/480.mp4",
            videoUrl720 = "http://test/720.mp4",
            videoUrl1080 = "http://test/1080.mp4"
        )
        viewModel.setEpisodes("anime_1", "Тест", listOf(ep), 0)

        val map = viewModel.getCurrentQualityMap()

        assertNotNull(map)
        assertTrue(map!!.containsKey("480"))
        assertTrue(map.containsKey("720"))
        assertTrue(map.containsKey("1080"))
    }

    @Test
    fun `getCurrentQualityMap использует videoUrl как 1080 если нет 1080`() {
        val ep = makeEpisode(videoUrl = "http://test/default.mp4")
        viewModel.setEpisodes("anime_1", "Тест", listOf(ep), 0)

        val map = viewModel.getCurrentQualityMap()

        assertNotNull(map)
        assertEquals("http://test/default.mp4", map!!["1080"])
    }

    @Test
    fun `getCurrentQualityMap возвращает null когда нет ни одного url`() {
        val ep = makeEpisode() // все videoUrl = null
        viewModel.setEpisodes("anime_1", "Тест", listOf(ep), 0)

        val map = viewModel.getCurrentQualityMap()

        assertNull(map)
    }

    // ==========================================
    // 🧪 СОХРАНЕНИЕ СОСТОЯНИЯ
    // ==========================================

    @Test
    fun `savePlayerState сохраняет позицию длительность и статус`() {
        viewModel.savePlayerState(5000L, 100000L, true)

        assertEquals(5000L, viewModel.savedPosition)
        assertEquals(100000L, viewModel.lastKnownDuration)
        assertTrue(viewModel.wasPlaying)
    }
}