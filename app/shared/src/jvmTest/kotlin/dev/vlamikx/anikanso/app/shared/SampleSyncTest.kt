// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.paging.PagingSource
import androidx.room3.executeSQL
import androidx.room3.useReaderConnection
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.home.domain.sections
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** A Sync of the Offline sample through the app's own dependency graph, with every Feature's steps (ADR-0070). */
class SampleSyncTest {

    @Test
    fun `a Sync succeeds and stores the sample Viewer and their Library`() = runSampleTest { graph ->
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
    }

    @Test
    fun `the Library shows the sample in tabs after a Sync`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()

        val anime = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first())
        val manga = assertNotNull(graph.libraryRepository.page(MediaType.MANGA, tab = null).first())

        for (page in listOf(anime, manga)) {
            assertEquals(MediaListStatus.entries.size, page.tabs.count { it.tab is LibraryTab.Status })
            assertEquals(page.tabs.first().count, page.rows.size)
        }
        assertEquals(2, anime.tabs.count { it.tab is LibraryTab.CustomList })
        assertTrue(anime.rows.any { it.airedEpisodes != null })
    }

    @Test
    fun `Home has every section of the sample Viewer after a Sync`() = runSampleTest { graph ->
        assertNull(graph.homeRepository.library().first())
        graph.syncRunner.syncNow()

        val library = assertNotNull(graph.homeRepository.library().first())
        val sections = library.sections()

        assertEquals(HomeSection.entries, sections.keys.toList())
        assertTrue(sections.values.sumOf { it.size } > 10)
    }

    @Test
    fun `the sample keeps the order the Viewer puts the Favourites in`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()
        val repository = graph.favouritesRepository

        for (kind in FavouriteKind.entries) {
            repository.fetchAll(kind).getOrThrow()
            val order = assertNotNull(repository.stored(kind).first()).items.map { it.id }.reversed()
            repository.reorder(kind, order).getOrThrow()
            repository.refreshAll().getOrThrow()

            assertEquals(order, assertNotNull(repository.stored(kind).first()).items.map { it.id }, "$kind")
        }
    }

    @Test
    fun `a Sync stores episodes that aired today and ones that come`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()

        val episodes = graph.database.airingScheduleDao().episodes().first()

        val now = Clock.System.now()
        assertTrue(episodes.any { it.airingAt <= now })
        assertTrue(episodes.any { it.airingAt > now })
        assertTrue(episodes.all { it.airingAt > now - 1.days - 1.minutes && it.airingAt < now + 7.days })
    }

    @Test
    fun `a Sync runs the Airing notifications, which the sample posts nowhere`() = runSampleTest { graph ->
        val before = Clock.System.now().toEpochMilliseconds()

        graph.syncRunner.syncNow()

        val postedThrough = assertNotNull(graph.database.notificationStateDao().state()).postedThrough
        assertTrue(postedThrough.toEpochMilliseconds() >= before)
        assertSame(SilentNotifier, graph.systemNotifier)
    }

    @Test
    fun `a Sync fills the Inbox with an item of each type`() = runSampleTest { graph ->
        // The second one finds them stored.
        repeat(2) { assertEquals(SyncOutcome.Done, graph.syncRunner.syncNow()) }

        val all = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 100, placeholdersEnabled = false)
        val items = assertIs<PagingSource.LoadResult.Page<Int, NotificationEntity>>(
            graph.database.notificationDao().newestFirst().load(all),
        ).data
        assertEquals(InboxItemType.entries.toSet(), items.map { it.type }.toSet())
        assertEquals(InboxItemType.entries.size, items.size)
        assertEquals(items.sortedByDescending { it.createdAt }, items)
        assertTrue(items.all { it.createdAt <= Clock.System.now() })
        for (item in items) {
            item.mediaId?.let { assertNotNull(graph.database.catalogueDao().media(it, showAdult = false).first()) }
        }
        assertNotNull(graph.database.notificationStateDao().state()?.inboxFetchedAt)
    }

    @Test
    fun `the sample Viewer has Favourites of every kind after a Sync`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()

        for (kind in FavouriteKind.entries) {
            val page = assertNotNull(graph.favouritesRepository.stored(kind).first(), "$kind")
            assertTrue(page.isComplete && page.items.size > 1, "$kind")
        }
        // More than AniList gives at once.
        assertTrue(assertNotNull(graph.favouritesRepository.stored(FavouriteKind.ANIME).first()).items.size > 25)
        assertEquals(5, graph.favouritesRepository.firstAnime(count = 5).first().size)
    }

    @Test
    fun `a heart tapped in the sample reaches it and stays through the next fetch`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()
        for (kind in FavouriteKind.entries) {
            val first = assertNotNull(graph.favouritesRepository.stored(kind).first()).items.first()

            assertEquals(Result.success(Unit), graph.favourites.toggle(kind, first.id))
            graph.favouritesRepository.refreshAll().getOrThrow()
            assertEquals(false, graph.favourites.heart(kind, first.id).first()?.isFavourite, "$kind")

            assertEquals(Result.success(Unit), graph.favourites.toggle(kind, first.id))
            graph.favouritesRepository.refreshAll().getOrThrow()
            assertEquals(first, graph.favouritesRepository.stored(kind).first()?.items?.last(), "$kind")
        }
    }

    @Test
    fun `an episode logged in the sample reaches it and stays through the next Sync`() = runSampleTest { graph ->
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
    }

    @Test
    fun `a changed Viewer option applies at once, and the next Sync keeps it`() = runSampleTest { graph ->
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
    }

    @Test
    fun `Profile shows the Stats of the sample Library after a Sync`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()

        val stats = graph.profileRepository.stats().filterIsInstance<Cached.Content<Stats>>().first().value

        assertNotNull(graph.profileRepository.viewer().first())
        val anime = graph.database.libraryDao().entries(MediaType.ANIME, showAdult = true).first()
        val planned = anime.count { it.entry.status == MediaListStatus.PLANNING }
        assertEquals(anime.size - planned, stats.anime.titles)
        assertTrue(stats.manga.titles > 0)
    }
}

/** The Custom lists that have an entry. No DAO gives them out yet. */
private suspend fun AppDatabase.customLists(): List<String> = useReaderConnection { connection ->
    connection.usePrepared("SELECT DISTINCT listName FROM custom_list_membership") { statement ->
        buildList { while (statement.step()) add(statement.getText(0)) }
    }
}
