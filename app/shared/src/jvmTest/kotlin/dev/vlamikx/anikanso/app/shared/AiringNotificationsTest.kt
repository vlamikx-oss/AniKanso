// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.LibraryMediaEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.vlamikx.anikanso.feature.notifications.testing.RecordingSystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration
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
    fun `while they are off nothing posts, and turning them on brings no backlog`() = airingTest {
        store(anime(1), progress = 0)
        airs(1, episode = 1, after = 1.hours)
        airs(1, episode = 2, after = 3.hours)
        airs(1, episode = 3, after = 5.hours)
        graph.deviceSettings.setAiringNotifications(false).getOrThrow()
        delay(2.hours)
        sync()
        assertEquals(emptyList(), notifier.posted)

        // The second one airs after that Sync and before the switch.
        delay(2.hours)
        graph.deviceSettings.setAiringNotifications(true).getOrThrow()
        delay(1.seconds)
        sync()
        assertEquals(emptyList(), notifier.posted)

        delay(1.hours)
        sync()
        assertEquals(listOf("1-3"), notifier.posted.map { it.key })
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

        assertIs<SyncOutcome.Rejected>(runStep())

        assertNull(graph.database.notificationStateDao().state())
        assertEquals(emptyList(), notifier.posted)
    }

    private class AiringTest(val graph: AiringGraph, val notifier: RecordingSystemNotifier) {

        suspend fun logIn() = graph.viewerWork.forEach { it.prepareLogin() }

        /** The step of `notifications` alone, because the others would fetch the Offline sample's Library. */
        suspend fun sync() = assertEquals(SyncOutcome.Done, runStep())

        suspend fun runStep(): SyncOutcome = graph.syncSteps.single { it.order == 50 }
            .run(SyncContext(VIEWER_ID, startedByPerson = false, firstAfterLogin = false, full = false))

        suspend fun airs(mediaId: Int, episode: Int, after: Duration) = graph.database.airingScheduleWriteDao()
            .upsert(listOf(AiringScheduleEntity(mediaId, episode, TestStart + after)))

        suspend fun store(media: MediaCard, progress: Int, status: MediaListStatus = MediaListStatus.CURRENT) {
            graph.database.catalogueDao().upsert(media = listOf(media))
            graph.database.libraryWriteDao().upsert(listOf(entry(media.id, status, progress)))
        }
    }

    /** Runs [test] for a Viewer who has just logged in, or whose login left no mark. */
    @OptIn(ExperimentalPathApi::class, ExperimentalCoroutinesApi::class) // `runCurrent`.
    private fun airingTest(loggedIn: Boolean = true, test: suspend AiringTest.() -> Unit): TestResult = runTest {
        val folder = createTempDirectory("anikanso-airing")
        val notifier = RecordingSystemNotifier()
        val graph = airingGraph(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            notifier,
        )
        try {
            graph.database.viewerWriteDao().replace(viewer)
            AiringTest(graph, notifier).run {
                if (loggedIn) logIn()
                graph.backgroundJobs.forEach { it.start() }
                // Until the jobs wait for something, with no time gone by.
                runCurrent()
                test()
            }
        } finally {
            graph.backgroundJobs.forEach { it.stop() }
            graph.database.close()
            folder.deleteRecursively()
        }
    }

    private fun TestScope.airingGraph(appDirs: AppDirs, notifier: SystemNotifier): AiringGraph =
        createGraphFactory<AiringGraph.Factory>().create(
            appDirs,
            BuildInfo(
                debug = false,
                // For its database in memory.
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
            TestDevice(TestDispatcherProvider(StandardTestDispatcher(testScheduler)), testClock(), notifier),
        )
}

/** What a test has in place of the device's own. */
internal class TestDevice(val dispatchers: DispatcherProvider, val clock: Clock, val notifier: SystemNotifier)

/** The desktop's graph, on a test's time and with a notifier that records. */
@DependencyGraph(
    AppScope::class,
    excludes = [DispatcherBindings::class, TimeBindings::class, PlatformNotifierBindings::class],
)
internal interface AiringGraph : AppGraphBase {

    val database: AppDatabase

    val syncSteps: Set<SyncStep>

    val viewerWork: Set<ViewerWork>

    val backgroundJobs: Set<BackgroundJob>

    @Provides
    fun dispatchers(device: TestDevice): DispatcherProvider = device.dispatchers

    @Provides
    fun clock(device: TestDevice): Clock = device.clock

    @Provides
    fun timeZone(): TimeZoneProvider = TestTimeZoneProvider

    @Provides
    fun notifier(device: TestDevice): SystemNotifier = device.notifier

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides appDirs: AppDirs,
            @Provides buildInfo: BuildInfo,
            @Provides device: TestDevice,
        ): AiringGraph
    }
}

private const val VIEWER_ID = 7

private val viewer = ViewerEntity(
    id = VIEWER_ID,
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.ROMAJI,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_10,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

private fun anime(
    id: Int,
    romaji: String = "Title $id",
    english: String? = null,
    episodes: Int? = null,
    isAdult: Boolean = false,
) = MediaCard(
    id = id,
    type = MediaType.ANIME,
    format = null,
    status = null,
    isAdult = isAdult,
    title = MediaTitle(romaji = romaji, english = english, native = null),
    cover = MediaCover(
        medium = "https://img.example/medium/$id.jpg",
        large = "https://img.example/large/$id.jpg",
        extraLarge = null,
        color = null,
    ),
    episodes = episodes,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)

private fun entry(mediaId: Int, status: MediaListStatus, progress: Int) = LibraryEntryRows(
    entry = LibraryEntryEntity(
        mediaId = mediaId,
        entryId = mediaId,
        status = status,
        scoreRaw = 0,
        progress = progress,
        progressVolumes = 0,
        rewatches = 0,
        priority = 0,
        private = false,
        notes = null,
        hiddenFromStatusLists = false,
        advancedScores = emptyMap(),
        startedYear = null,
        startedMonth = null,
        startedDay = null,
        completedYear = null,
        completedMonth = null,
        completedDay = null,
        createdAt = null,
        updatedAt = null,
    ),
    media = LibraryMediaEntity(mediaId, synonyms = emptyList(), searchText = ""),
    genres = emptySet(),
    customLists = emptySet(),
)
