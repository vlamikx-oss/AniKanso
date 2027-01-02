// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.GenresAndTags
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.LibraryStatuses
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.vlamikx.anikanso.feature.discover.domain.SearchRequest
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.io.path.listDirectoryEntries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** What the packaged app does for `scripts/ci/desktop-smoke.sh`, which reads the three lines spelled out here. */
class SmokeTestTest {

    @Test
    fun `the lines are the ones the script looks for`() {
        assertEquals(
            "anikanso: smoke test: took dev.vlamikx.anikanso on the session bus",
            nameTakenLine(DesktopApp.Installed.busName),
        )
        assertEquals("anikanso: smoke test: Home drawn in 812 ms", homeDrawnLine(812.milliseconds))
        assertEquals("anikanso: smoke test: the first Chart loaded with 15 titles", chartLoadedLine(15))
    }

    @Test
    fun `each training start gets empty folders of its own`() {
        val first = throwawayAppDirs()
        val second = throwawayAppDirs()

        assertEquals(6, listOf(first, second).flatMap { listOf(it.data, it.config, it.cache) }.distinct().size)
        assertTrue(first.data.parent.listDirectoryEntries().isEmpty())
    }

    @Test
    fun `a Chart that loads passes, once it is no longer being fetched`() = runTest {
        val old = RowTitles(listOf(media), TitleLanguage.ROMAJI, withAdult = false)
        val new = RowTitles(listOf(media, media), TitleLanguage.ROMAJI, withAdult = false)

        val chart = answering(Cached.Content(old, refreshing = true), Cached.Content(new, refreshing = false))

        assertEquals(Result.success(2), chart.fetchFirstChart())
        assertTrue(loadsFromAniList(chart))
    }

    @Test
    fun `a Chart that fails or is empty fails the test`() = runTest {
        val error = AppError.Network()
        val empty = RowTitles(emptyList(), TitleLanguage.ROMAJI, withAdult = false)

        assertEquals(Result.failure(error), answering(Cached.Loading, Cached.Failed(error)).fetchFirstChart())
        assertEquals(
            Result.failure(error),
            answering(Cached.Content(empty, refreshing = false, failure = error)).fetchFirstChart(),
        )
        assertFalse(loadsFromAniList(answering(Cached.Content(empty, refreshing = false))))
    }

    private val media = MediaCard(
        id = 1,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = "Tomoshibi", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    )

    private fun answering(vararg states: Cached<RowTitles>) = object : DiscoverRepository {
        override val shownType: Flow<MediaType> = emptyFlow()
        override val showAdult: Flow<Boolean> = emptyFlow()
        override val titleLanguage: Flow<TitleLanguage> = emptyFlow()
        override val staffNameLanguage: Flow<StaffNameLanguage> = emptyFlow()
        override val libraryStatuses: Flow<LibraryStatuses> = emptyFlow()

        override suspend fun setShownType(type: MediaType) = Result.success(Unit)

        override fun row(row: LandingRow, refresh: Boolean) = flowOf(*states)

        override fun chart(chart: Chart, onRefreshed: (Throwable?) -> Unit) = emptyFlow<PagingData<RankedTitle>>()

        override fun season(chart: SeasonalChart, onRefreshed: (Throwable?) -> Unit) =
            emptyFlow<PagingData<RankedTitle>>()

        override fun search(request: SearchRequest, onRefreshed: (Throwable?) -> Unit) =
            emptyFlow<PagingData<SearchResult>>()

        override fun genresAndTags() = emptyFlow<Cached<GenresAndTags>>()
    }
}
