// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import dev.vlamikx.anikanso.feature.home.domain.HomeRules
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A Sync of the Offline sample through the app's own dependency graph, with every Feature's steps (ADR-0070). */
class SampleSyncTest {

    private val folder: Path = createTempDirectory("anikanso-sample-sync")

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `a Sync succeeds and stores the sample Viewer and their Library`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )

        assertEquals(SyncOutcome.Done, graph.syncRunner.syncNow())

        assertNotNull(graph.database.viewerDao().id())
        val anime = graph.database.libraryDao().entries(MediaType.ANIME, showAdult = true).first().map { it.entry }
        val manga = graph.database.libraryDao().entries(MediaType.MANGA, showAdult = true).first().map { it.entry }
        assertEquals(MediaListStatus.entries.toSet(), (anime + manga).map { it.status }.toSet())
        assertTrue(anime.count { it.status == MediaListStatus.CURRENT } >= 60)
        assertNotNull(graph.database.libraryDao().sync().first())
        assertEquals(2, graph.database.customLists().size)

        // The next one walks what changed. Without a marker that is every entry, on more than one page.
        graph.database.useWriterConnection {
            it.executeSQL("DELETE FROM library_entry")
            it.executeSQL("UPDATE library_sync SET newestUpdatedAt = NULL")
        }
        assertEquals(SyncOutcome.Done, graph.syncRunner.sync(SyncTrigger.Automatic))
        val walked = graph.database.libraryDao().entries(MediaType.ANIME, showAdult = true).first().map { it.entry }
        assertEquals(anime.toSet(), walked.toSet())
        assertNotNull(graph.database.libraryDao().sync().first()?.newestUpdatedAt)
        graph.database.close()
    }

    @Test
    fun `the Library shows the sample in tabs after a Sync`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )
        graph.syncRunner.syncNow()

        val anime = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first())
        val manga = assertNotNull(graph.libraryRepository.page(MediaType.MANGA, tab = null).first())

        for (page in listOf(anime, manga)) {
            assertEquals(MediaListStatus.entries.size, page.tabs.count { it.tab is LibraryTab.Status })
            assertEquals(page.tabs.first().count, page.rows.size)
        }
        assertEquals(2, anime.tabs.count { it.tab is LibraryTab.CustomList })
        assertTrue(anime.rows.any { it.airedEpisodes != null })
        graph.database.close()
    }

    @Test
    fun `Home continues what the sample Viewer is watching after a Sync`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )
        assertNull(graph.homeRepository.library().first())
        graph.syncRunner.syncNow()

        val library = assertNotNull(graph.homeRepository.library().first())
        val continued = HomeRules(graph.clock, graph.timeZoneProvider).continued(library)

        assertTrue(continued.count { it.media.type == MediaType.ANIME && it.status == MediaListStatus.CURRENT } > 10)
        assertTrue(continued.any { it.media.type == MediaType.MANGA })
        graph.database.close()
    }

    @Test
    fun `an episode logged in the sample reaches it and stays through the next Sync`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )
        graph.syncRunner.syncNow()
        val row = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first()).rows
            .first { row -> row.media.progressLimit(row.airedEpisodes)?.let { row.progress + 1 < it } ?: true }

        assertEquals(IncrementResult.Progressed, graph.libraryEntryActions.incrementProgress(row.media.id))
        assertEquals(1, graph.libraryOutbox.pending.first()?.count)
        assertEquals(FlushOutcome.Done, graph.libraryOutbox.flush())
        assertNull(graph.libraryOutbox.pending.first())
        // It fetches everything from the sample again.
        assertEquals(SyncOutcome.Done, graph.syncRunner.syncNow())

        val page = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first())
        // The last updated comes first, and the edit is newer than anything in the sample.
        assertEquals(row.media.id to row.progress + 1, page.rows.first().run { media.id to progress })
        graph.database.close()
    }

    @Test
    fun `a changed Viewer option applies at once, and the next Sync keeps it`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )
        graph.syncRunner.syncNow()
        suspend fun planned() = assertNotNull(
            graph.libraryRepository.page(MediaType.ANIME, LibraryTab.Status(MediaListStatus.PLANNING)).first(),
        )
        suspend fun adults() = MediaListStatus.entries.sumOf { status ->
            assertNotNull(graph.libraryRepository.page(MediaType.ANIME, LibraryTab.Status(status)).first())
                .rows.count { it.media.isAdult }
        }
        assertTrue(adults() > 0)

        graph.viewerOptions.update(ViewerOption.AdultContent(shown = false)).getOrThrow()
        graph.viewerOptions.update(ViewerOption.Titles(TitleLanguage.NATIVE)).getOrThrow()
        graph.viewerOptions.update(ViewerOption.Scores(ScoreFormat.POINT_3)).getOrThrow()

        repeat(2) {
            assertEquals(0, adults())
            assertEquals(TitleLanguage.NATIVE, planned().titleLanguage)
            assertEquals(ScoreFormat.POINT_3, planned().scoreFormat)
            graph.syncRunner.syncNow()
        }

        graph.viewerOptions.update(ViewerOption.AdultContent(shown = true)).getOrThrow()
        assertTrue(adults() > 0)
        graph.database.close()
    }

    @Test
    fun `Profile shows the Stats of the sample Library after a Sync`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )
        graph.syncRunner.syncNow()

        val stats = graph.profileRepository.stats().filterIsInstance<Cached.Content<Stats>>().first().value

        assertNotNull(graph.profileRepository.viewer().first())
        val anime = graph.database.libraryDao().entries(MediaType.ANIME, showAdult = true).first()
        val planned = anime.count { it.entry.status == MediaListStatus.PLANNING }
        assertEquals(anime.size - planned, stats.anime.titles)
        assertTrue(stats.manga.titles > 0)
        graph.database.close()
    }
}

/** The Custom lists that have an entry. No DAO gives them out yet. */
private suspend fun AppDatabase.customLists(): List<String> = useReaderConnection { connection ->
    connection.usePrepared("SELECT DISTINCT listName FROM custom_list_membership") { statement ->
        buildList { while (statement.step()) add(statement.getText(0)) }
    }
}

/** A job in the background that only records whether it was started and stopped. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class, binding = binding<BackgroundJob>())
@ExposeImplBinding
@Inject
internal class RecordedJob : BackgroundJob {
    val calls = MutableStateFlow(emptyList<String>())

    override fun start() = calls.update { it + "start" }

    override fun stop() = calls.update { it + "stop" }
}

/** The desktop's graph, which also gives out its database. */
@DependencyGraph(AppScope::class)
internal interface SampleGraph : AppGraphBase {

    val database: AppDatabase

    val timeZoneProvider: TimeZoneProvider

    val homeRepository: HomeRepository

    val libraryRepository: LibraryRepository

    val libraryEntryActions: LibraryEntryActions

    val libraryOutbox: LibraryOutbox

    val profileRepository: ProfileRepository

    val viewerOptions: ViewerOptions

    val loginRepository: LoginRepository

    val recordedJob: RecordedJob

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides appDirs: AppDirs, @Provides buildInfo: BuildInfo): SampleGraph
    }
}
