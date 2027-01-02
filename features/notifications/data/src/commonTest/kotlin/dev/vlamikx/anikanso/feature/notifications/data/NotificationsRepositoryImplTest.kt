// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.NotificationStateEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

/** What the device keeps for the notifications (ADR-0075), on a real database. */
class NotificationsRepositoryImplTest {

    @Test
    fun aLoginStartsEverythingFromNow() = repositoryTest { repository, database ->
        database.viewerWriteDao().replace(viewer)
        val old = NotificationStateEntity(TestStart, seenAt = TestStart, inboxFetchedAt = TestStart)
        database.notificationStateWriteDao().set(old)
        delay(2.hours)

        repository.prepareLogin()

        val now = TestStart + 2.hours
        assertEquals(
            NotificationStateEntity(postedThrough = now, seenAt = now, inboxFetchedAt = null),
            database.notificationStateDao().state(),
        )
    }

    @Test
    fun theMarkMovesAloneAndWhatTheInboxKeepsStays() = repositoryTest { repository, database ->
        database.viewerWriteDao().replace(viewer)
        val state = NotificationStateEntity(TestStart, seenAt = TestStart, inboxFetchedAt = TestStart)
        database.notificationStateWriteDao().set(state)

        repository.setPostedThrough(TestStart + 1.hours)

        assertEquals(TestStart + 1.hours, repository.postedThrough().first())
        assertEquals(state.copy(postedThrough = TestStart + 1.hours), database.notificationStateDao().state())
    }

    @Test
    fun aGuestHasNoMarkAndNoLanguage() = repositoryTest { repository, database ->
        repository.setPostedThrough(TestStart)

        assertNull(repository.postedThrough().first())
        assertNull(repository.titleLanguage())
        assertNull(database.notificationStateDao().state())
    }

    @Test
    fun theTitlesAreInTheViewersLanguage() = repositoryTest { repository, database ->
        database.viewerWriteDao().replace(viewer)

        assertEquals(TitleLanguage.NATIVE, repository.titleLanguage())
    }

    private fun repositoryTest(test: suspend (NotificationsRepositoryImpl, AppDatabase) -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        try {
            test(NotificationsRepositoryImpl(database, testClock()), database)
        } finally {
            database.close()
        }
    }
}

private val viewer = ViewerEntity(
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
