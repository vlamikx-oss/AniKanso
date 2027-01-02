// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.notifications.domain.AiringNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

/** The notifications' part of a Sync, on a real database. */
class NotificationsSyncStepTest {

    @Test
    fun theInboxComesAfterTheAiringNotificationsAndAlwaysInTheLaterLane() = inboxTest {
        delay(1.hours)
        remote.enqueue {
            assertEquals(TestStart + 1.hours, state()?.postedThrough, "The airing pass is over.")
            page(1..1, hasNext = false)
        }

        // A person's Sync is in the Now lane otherwise.
        assertEquals(SyncOutcome.Done, step().run(context))

        assertEquals(listOf(Lane.Later), remote.calls.map { it.lane })
        assertEquals(listOf(1), stored())
        assertEquals(50, step().order)
    }

    @Test
    fun aFailureOfTheInboxSaysHowTheSyncGoesOn() = inboxTest {
        val outcomes = mapOf(
            AppError.Network() to SyncOutcome.TemporaryFailure(SyncOutcome.TemporaryFailure.Reason.Offline),
            ScriptedNotificationsRemoteDataSource.RefusedToken to SyncOutcome.TokenRefused,
            AppError.NotFound().let { it to SyncOutcome.Rejected(it) },
        )
        for ((error, outcome) in outcomes) {
            remote.enqueue(Result.failure(error))
            assertEquals(outcome, step().run(context))
        }
    }

    private fun InboxTest.step(): NotificationsSyncStep {
        val airing = PostAiringNotificationsUseCase(
            episodes = { emptyList() },
            switch = { flowOf(true) },
            repository = NotificationsRepositoryImpl(database, clock),
            notifier = NoNotifier,
            clock = clock,
        )
        return NotificationsSyncStep(airing, inbox)
    }

    private val context = SyncContext(viewer.id, startedByPerson = true, firstAfterLogin = false, full = true)

    private object NoNotifier : AiringNotifier {
        override suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?) =
            error("Nothing aired.")

        override suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?) =
            error("Nothing aired.")
    }
}
