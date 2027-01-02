// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.AniListThrottle
import dev.vlamikx.anikanso.core.network.NetworkBindings
import dev.vlamikx.anikanso.core.network.NetworkSignals
import dev.vlamikx.anikanso.core.network.SteadyNetwork
import dev.vlamikx.anikanso.core.network.TokenSource
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * AniList also answers a Guest who filters by the Library, with every title. So such a search goes out with the
 * Viewer's token, or not at all.
 */
class LibraryFilterOnTheWireTest {

    @Test
    fun aSearchInTheLibraryIsNotSentWithoutTheToken() = runTest {
        val engine = ScriptedHttpEngine(testClock())
        engine.enqueue(ScriptedAnswer(body = """{"data":{"Page":{"pageInfo":{"hasNextPage":false},"media":[]}}}"""))

        val filtered = remote(engine, token = null).search(SearchFilters(library = LibraryFilter.ONLY))

        assertIs<AppError.TokenRefused>(filtered.exceptionOrNull())
        assertEquals(emptyList(), engine.requests)
        // A Guest's own search still is.
        assertEquals(true, remote(engine, token = null).search(SearchFilters()).isSuccess)
    }

    @Test
    fun withTheTokenItSaysWhichTitles() = runTest {
        val engine = ScriptedHttpEngine(testClock())
        engine.enqueue(ScriptedAnswer(body = """{"data":{"Page":{"pageInfo":{"hasNextPage":false},"media":[]}}}"""))

        val found = remote(engine, token = "secret").search(SearchFilters(library = LibraryFilter.HIDE))

        assertEquals(true, found.isSuccess)
        assertContains(engine.requests.single().body, """"onList":false""")
    }

    private suspend fun DiscoverRemoteDataSource.search(filters: SearchFilters) = searchMedia(
        MediaSearch(MediaType.ANIME, query = "", filters, MediaOrder.POPULARITY),
        page = 1,
        showAdult = false,
        lane = Lane.Now,
    )

    /** Over the app's own client. */
    private fun TestScope.remote(engine: ScriptedHttpEngine, token: String?): DiscoverRemoteDataSource {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val build = BuildInfo(
            debug = false,
            offlineSample = false,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        )
        val client = NetworkBindings
            .provideApolloClient(
                NetworkBindings.provideNetworkConfig(build),
                AniListThrottle(testClock(), dispatchers, SteadyNetwork),
                FixedToken(token),
                NetworkSignals.None,
                dispatchers,
            )
            .newBuilder()
            .httpEngine(engine)
            .build()
        return ApolloDiscoverRemoteDataSource(client)
    }

    private class FixedToken(private val token: String?) : TokenSource {
        override suspend fun current(): String? = token

        override suspend fun reportRefused(token: String) = Unit

        override suspend fun refresh(): String? = null
    }
}
