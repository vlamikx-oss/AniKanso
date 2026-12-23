// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.ChartTitles
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Duration.Companion.milliseconds

/** What the packaged app does for `scripts/ci/desktop-smoke.sh`, which reads the two lines spelled out here. */
class SmokeTestTest {

    @Test
    fun `the lines are the ones the script looks for`() {
        assertEquals("anikanso: smoke test: Home drawn in 812 ms", homeDrawnLine(812.milliseconds))
        assertEquals("anikanso: smoke test: the first Chart loaded with 15 titles", chartLoadedLine(15))
    }

    @Test
    @OptIn(ExperimentalPathApi::class)
    fun `the first Chart loads through the app's own graph`() = runTest {
        val folder = createTempDirectory("anikanso-smoke")
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(debug = false, offlineSample = true),
        )

        assertEquals(Result.success(15), graph.discoverRepository.fetchFirstChart())

        graph.database.close()
        folder.deleteRecursively()
    }

    @Test
    fun `a Chart that fails or is empty fails the test`() = runTest {
        val error = AppError.Network()
        val empty = ChartTitles(emptyList(), TitleLanguage.ROMAJI)

        assertEquals(Result.failure(error), answering(Cached.Loading, Cached.Failed(error)).fetchFirstChart())
        assertEquals(
            Result.failure(error),
            answering(Cached.Content(empty, refreshing = false, failure = error)).fetchFirstChart(),
        )
        assertFalse(loadsFromAniList(answering(Cached.Content(empty, refreshing = false))))
    }

    private fun answering(vararg states: Cached<ChartTitles>) = object : DiscoverRepository {
        override val shownType: Flow<MediaType> = emptyFlow()
        override val titleLanguage: Flow<TitleLanguage> = emptyFlow()

        override suspend fun setShownType(type: MediaType) = Result.success(Unit)

        override fun row(row: LandingRow, refresh: Boolean) = flowOf(*states)

        override fun chart(chart: Chart, onRefreshed: (Throwable?) -> Unit) = emptyFlow<PagingData<RankedTitle>>()
    }
}
