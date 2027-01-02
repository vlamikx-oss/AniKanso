// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Who gets an Airing notification, and what it says (ADR-0075): `notifications`' step of a Sync, in the app's own
 * dependency graph. The database is real, the clock is virtual, and what the system would show is recorded.
 */
class AiringNotificationsTest {

    @Test
    fun `an episode posts one notification, which opens its anime`() = airingTest {
        store(anime(21, "One Piece"), progress = 4)
        airs(21, episode = 5, after = 1.hours)
        delay(1.hours)

        sync()

        val expected = SystemNotification(
            kind = NotificationKind.Airing,
            key = "21-5",
            title = "One Piece",
            text = "Episode 5 aired",
            cover = "https://img.example/large/21.jpg",
            isAdult = false,
            target = MediaKey(21),
        )
        assertEquals(listOf(expected), notifier.posted)
    }

    @Test
    fun `every episode of what is watched or rewatched posts, and of a planned anime only the premiere`() {
        val expected = mapOf(
            MediaListStatus.CURRENT to listOf(1, 2),
            MediaListStatus.REPEATING to listOf(1, 2),
            MediaListStatus.PLANNING to listOf(1),
            MediaListStatus.COMPLETED to emptyList(),
            MediaListStatus.PAUSED to emptyList(),
            MediaListStatus.DROPPED to emptyList(),
        )
        assertEquals(MediaListStatus.entries.toSet(), expected.keys)
        for ((status, episodes) in expected) {
            airingTest {
                store(anime(1), progress = 0, status)
                airs(1, episode = 1, after = 1.hours)
                airs(1, episode = 2, after = 2.hours)
                delay(2.hours)

                sync()

                assertEquals(episodes.map { "1-$it" }, notifier.posted.map { it.key }, "$status")
            }
        }
    }

    @Test
    fun `an episode that the progress covers never posts`() = airingTest {
        store(anime(1), progress = 5)
        for (episode in 4..6) airs(1, episode, after = 1.hours)
        delay(1.hours)

        sync()

        assertEquals(listOf("1-6"), notifier.posted.map { it.key })
    }

    @Test
    fun `an adult title posts only while adult content is on`() = airingTest {
        store(anime(1, isAdult = true), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 3.hours)
        graph.database.viewerWriteDao().setDisplayAdultContent(VIEWER_ID, shown = false)
        delay(2.hours)
        sync()
        assertEquals(emptyList(), notifier.posted)

        graph.database.viewerWriteDao().setDisplayAdultContent(VIEWER_ID, shown = true)
        delay(2.hours)
        sync()

        assertEquals(listOf("1-2" to true), notifier.posted.map { it.key to it.isAdult })
    }

    @Test
    fun `an episode posts once it has aired, and never twice`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        delay(1.hours - 1.seconds)
        sync()
        assertEquals(emptyList(), notifier.posted)

        delay(1.seconds)
        repeat(3) {
            sync()
            delay(1.hours)
        }

        assertEquals(listOf("1-1"), notifier.posted.map { it.key })
    }

    @Test
    fun `what aired over a day ago never posts`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 1.hours + 1.seconds)
        delay(1.days + 1.hours + 1.seconds)

        sync()

        assertEquals(listOf("1-2"), notifier.posted.map { it.key })
    }

    @Test
    fun `a login starts from now, also when the same Viewer comes back`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = (-1).minutes)
        sync()
        assertEquals(emptyList(), notifier.posted, "it aired before the login")

        airs(1, episode = 2, after = 1.hours)
        delay(2.hours)
        logIn()
        sync()

        assertEquals(emptyList(), notifier.posted)
        assertEquals(TestStart + 2.hours, graph.database.notificationStateDao().state()?.seenAt)
    }

    @Test
    fun `without a mark nothing posts, and the next episode does`() = airingTest(loggedIn = false) {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = (-1).minutes)
        airs(1, episode = 2, after = 1.hours)

        sync()
        assertEquals(emptyList(), notifier.posted)

        delay(1.hours)
        sync()
        assertEquals(listOf("1-2"), notifier.posted.map { it.key })
    }

    @Test
    fun `while they are off nothing posts, now or later`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        graph.deviceSettings.setAiringNotifications(false).getOrThrow()
        delay(1.hours)
        sync()
        graph.deviceSettings.setAiringNotifications(true).getOrThrow()

        sync()

        assertEquals(emptyList(), notifier.posted)
    }

    @Test
    fun `the title is in the Viewer's language`() = airingTest {
        graph.database.viewerWriteDao().setTitleLanguage(VIEWER_ID, TitleLanguage.ENGLISH)
        store(anime(1, "Sousou no Frieren", english = "Frieren"), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        delay(1.hours)

        sync()

        assertEquals(listOf("Frieren"), notifier.posted.map { it.title })
    }

    @Test
    fun `the final episode is named only when it is known to be`() = airingTest {
        store(anime(1, episodes = 12), progress = 11)
        store(anime(2, episodes = 13), progress = 11)
        store(anime(3, episodes = null), progress = 11)
        for (mediaId in 1..3) airs(mediaId, episode = 12, after = 1.hours)
        delay(1.hours)

        sync()

        assertEquals(
            listOf("Episode 12 aired · Final episode", "Episode 12 aired", "Episode 12 aired"),
            notifier.posted.map { it.text },
        )
    }

    @Test
    fun `more than three are one notification, which opens Home`() = airingTest {
        for (mediaId in 1..3) store(anime(mediaId, "Title $mediaId"), progress = 0)
        for (mediaId in 1..3) airs(mediaId, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 2.hours)
        delay(2.hours)

        sync()

        val combined = notifier.posted.single()
        assertEquals("4 episodes aired", combined.title)
        assertEquals("Title 1, Title 2, Title 3", combined.text)
        assertEquals(HomeKey, combined.target)
        assertNull(combined.cover)
    }

    @Test
    fun `nothing is kept of a Viewer who logged out`() = airingTest {
        graph.database.sessionDataDao().wipe()

        sync()

        assertNull(graph.database.notificationStateDao().state())
        assertEquals(emptyList(), notifier.posted)
    }
}
