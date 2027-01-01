// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/** What the stored airing schedule says as time goes by, on real Room and the virtual clock. */
class StoredAiringTest {

    private val card = fullMedia.copy(status = MediaStatus.RELEASING, nextAiringEpisode = AiringEpisode(5, TestStart))

    @Test
    fun anEpisodeHasAiredFromTheMomentItAirs() = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val clock = testClock()
        database.catalogueDao().upsert(media = listOf(card))
        database.libraryWriteDao().upsert(listOf(libraryRows(card.id)))

        database.airingScheduleDao().storedAiring(clock).test {
            // Nothing is stored, so the card's own next episode tells.
            val none = awaitItem()
            assertSame(card, none.withNextEpisode(card))
            assertEquals(4, none.airedEpisodes(card))

            val episodes = listOf(
                AiringScheduleEntity(card.id, episode = 7, TestStart + 2.hours),
                AiringScheduleEntity(card.id, episode = 5, TestStart),
                AiringScheduleEntity(card.id, episode = 6, TestStart + 90.seconds),
            )
            database.airingScheduleWriteDao().replace(from = TestStart, keptSince = TestStart, episodes)
            val before = awaitItem()
            assertEquals(5, before.airedEpisodes(card))
            assertEquals(6, before.withNextEpisode(card).nextAiringEpisode?.episode)

            val after = awaitItem()
            assertEquals(TestStart + 90.seconds, clock.now())
            assertEquals(6, after.airedEpisodes(card))
            assertEquals(AiringEpisode(7, TestStart + 2.hours), after.withNextEpisode(card).nextAiringEpisode)

            // Once all have aired, the card keeps the one it had.
            val last = awaitItem()
            assertEquals(TestStart + 2.hours, clock.now())
            assertEquals(7, last.airedEpisodes(card))
            assertEquals(card, last.withNextEpisode(card))
            assertEquals(null, last.airedEpisodes(card.copy(status = MediaStatus.HIATUS)))
        }
        database.close()
    }
}
