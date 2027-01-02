// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import androidx.paging.PagingSource
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.database.NotificationStateEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

internal val viewer = ViewerEntity(
    id = 7,
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.NATIVE,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_10,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

/** The Inbox of a logged-in Viewer, which AniList answers for as scripted. */
internal class InboxTest(val scope: TestScope, val database: AppDatabase) {
    val clock = scope.testClock()
    val remote = ScriptedNotificationsRemoteDataSource()
    val inbox = InboxFetch(remote, database, clock)

    /** The pages that were asked for. */
    val pages: List<Int> get() = remote.calls.map { it.page }

    suspend fun walk(): Result<Boolean> = inbox.walk(viewer.id, Lane.Later)

    /** A [walk] that succeeds. */
    suspend fun walkThrough() = assertNull(walk().exceptionOrNull())

    /** Loads an older page, and says whether the Inbox ends with it. */
    suspend fun fetchOlder(): Boolean = inbox.fetchOlder(Lane.Now).getOrThrow()

    suspend fun store(ids: Iterable<Int>) = database.notificationWriteDao().upsert(ids.map { item(it) })

    suspend fun state(): NotificationStateEntity? = database.notificationStateDao().state()

    /** The ids of all the stored items, in the order the Inbox shows them. */
    suspend fun stored(): List<Int> = storedItems().map { it.id }

    suspend fun storedItems(): List<NotificationEntity> {
        val all = PagingSource.LoadParams.Refresh<Int>(key = null, loadSize = 1_000, placeholdersEnabled = false)
        return assertIs<PagingSource.LoadResult.Page<Int, NotificationEntity>>(
            database.notificationDao().newestFirst().load(all),
        ).data
    }
}

internal fun inboxTest(test: suspend InboxTest.() -> Unit): TestResult = runTest {
    val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
    try {
        database.viewerWriteDao().replace(viewer)
        database.notificationStateWriteDao().set(NotificationStateEntity(TestStart, TestStart, inboxFetchedAt = null))
        InboxTest(this, database).test()
    } finally {
        database.close()
    }
}

/** An aired episode of the title with the same id. A higher id is newer. */
internal fun item(id: Int) =
    NotificationEntity(id, InboxItemType.AIRING, createdAt = TestStart + id.minutes, mediaId = id, episode = 1)

/** A page with an item for each of the [ids]. */
internal fun page(ids: Iterable<Int>, hasNext: Boolean = true) =
    Result.success(InboxPage(ids.map { FetchedInboxItem(item(it), media = card(it)) }, hasNext))

internal fun card(id: Int) = MediaCard(
    id = id,
    type = MediaType.ANIME,
    format = null,
    status = null,
    isAdult = false,
    title = MediaTitle(romaji = "Title $id", english = null, native = null),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)
