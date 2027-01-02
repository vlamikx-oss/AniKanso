// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.useReaderConnection
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/** What a logout and a login delete. A new table joins [Wiped] or [Kept], and gets a row in [seed]. */
class SessionDataDaoTest {

    @Test
    fun everyTableIsEitherWipedOrTheCatalogues() = runSeededTest { database ->
        assertEquals(
            (Wiped + Kept).sorted(),
            database.tables(),
            "A new table is either the Viewer's, and SessionDataDao.wipe() deletes it, or the Catalogue's.",
        )
        for (table in database.tables()) assertTrue(database.rowsIn(table) > 0, "seed() leaves $table empty.")
    }

    @Test
    fun logoutDeletesTheViewersDataAndAdultMediaAndKeepsTheCatalogue() = runSeededTest { database ->
        database.sessionDataDao().wipe()

        for (table in Wiped) assertEquals(0, database.rowsIn(table), table)
        for (table in Kept) assertTrue(database.rowsIn(table) > 0, table)
        assertNull(database.snapshotDao().snapshot(VIEWER_STATS_KEY).first())
        assertNotNull(database.catalogueDao().media(fullMedia.id, showAdult = true).first())
        assertEquals(null, database.catalogueDao().media(adultMedia.id, showAdult = true).first())
        assertEquals(1, database.rowsIn("media_detail"), "The adult media's details go with it.")
        assertEquals(1, database.rowsIn("media_section"), "The adult media's sections go with it.")
    }

    @Test
    fun loginDeletesThePagedListsAlone() = runSeededTest { database ->
        val before = database.tables().associateWith { database.rowsIn(it) }

        database.sessionDataDao().resetLists()

        for ((table, rows) in before) {
            assertEquals(if (table in PagedLists) 0 else rows, database.rowsIn(table), table)
        }
    }

    private fun runSeededTest(test: suspend (AppDatabase) -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        database.seed()
        test(database)
        database.close()
    }

    /** Puts at least one row in every table. */
    private suspend fun AppDatabase.seed() {
        catalogueDao().upsert(
            media = listOf(fullMedia, adultMedia),
            people = listOf(PersonCard(PersonKind.STUDIO, id = 1, name = PersonName(full = "Studio"))),
        )
        for (media in listOf(
            fullMedia,
            adultMedia,
        )) {
            catalogueDao().upsertDetail(media, fullDetail.copy(mediaId = media.id))
            snapshotDao().upsertSection(MediaSectionEntity(media.id, STATS_SECTION, json = "{}", TestStart))
        }
        remoteKeyDao().upsert(RemoteKeyEntity("items", nextPage = 2, fetchedAt = TestStart, lastUsedAt = TestStart))
        pagedListDao().insert(
            listOf(PagedListItemEntity("items", position = 0, PagedItemKind.MEDIA, fullMedia.id, edge = null)),
        )
        viewerWriteDao().replace(testViewer)
        libraryWriteDao().upsert(listOf(libraryRows(fullMedia.id), libraryRows(adultMedia.id)))
        libraryWriteDao().setSync(LibrarySyncEntity(newestUpdatedAt = null, lastFullFetchAt = TestStart))
        libraryEditWriteDao().upsertPending(listOf(testPendingEdit))
        airingScheduleWriteDao().upsert(
            listOf(AiringScheduleEntity(fullMedia.id, episode = 1150, airingAt = TestStart)),
        )
        statsWriteDao().replace(testViewer.id, json = "{}", fetchedAt = TestStart)
        favouriteWriteDao().replace(FavouriteKind.ANIME, listOf(fullMedia.id, adultMedia.id), fetchedAt = TestStart)
        notificationWriteDao().upsert(
            listOf(NotificationEntity(id = 1, InboxItemType.AIRING, TestStart, mediaId = fullMedia.id, episode = 5)),
        )
        notificationStateWriteDao().set(testNotificationState)
        snapshotDao().upsert(
            SnapshotEntity("genres-tags", json = "{}", fetchedAt = TestStart, lastOpenedAt = TestStart),
        )
    }

    private val adultMedia = fullMedia.copy(id = 22, isAdult = true)
}

/** An edit of the progress of [fullMedia]'s entry. */
internal val testPendingEdit = PendingEditEntity(
    mediaId = fullMedia.id,
    field = PendingField.PROGRESS,
    base = "3",
    value = "4",
    editedAt = TestStart,
)

/** Each of its times is another one. */
internal val testNotificationState = NotificationStateEntity(
    postedThrough = TestStart,
    seenAt = TestStart - 1.hours,
    inboxFetchedAt = TestStart - 2.hours,
)

/** The lists that were fetched with or without adult content. */
private val PagedLists = setOf("paged_list_item", "remote_keys")

/** What logout empties: every Viewer-owned table, and the paged lists. */
private val Wiped = PagedLists + setOf(
    "viewer",
    "library_entry",
    "library_media",
    "library_media_genre",
    "custom_list_membership",
    "library_sync",
    "pending_edit",
    "airing_schedule",
    "favourite",
    "favourite_sync",
    "notification",
    "notification_state",
)

/** The Catalogue's tables. Logout deletes only the adult media in them, and the Viewer's Stats. */
private val Kept = setOf("media", "media_detail", "media_section", "person", "snapshot")

/** The tables of the app's entities, sorted: neither SQLite's own nor Room's. */
private suspend fun AppDatabase.tables(): List<String> = useReaderConnection { connection ->
    connection.usePrepared(
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
            "AND name NOT LIKE 'room_%' AND name != 'android_metadata' ORDER BY name",
    ) { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }
}

internal suspend fun AppDatabase.rowsIn(table: String): Int = useReaderConnection { connection ->
    connection.usePrepared("SELECT COUNT(*) FROM `$table`") { statement ->
        statement.step()
        statement.getLong(0).toInt()
    }
}
