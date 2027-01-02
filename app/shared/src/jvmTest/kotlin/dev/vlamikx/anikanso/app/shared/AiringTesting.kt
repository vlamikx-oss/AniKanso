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
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZoneProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.vlamikx.anikanso.feature.notifications.domain.NextAiringNotificationUseCase
import dev.vlamikx.anikanso.feature.notifications.testing.RecordingSystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/** A Viewer's device, whose Library and airing schedule a test fills. */
internal class AiringTest(device: TestDevice, val graph: AiringGraph, val scope: CoroutineScope) {
    val notifier = device.notifier
    val clock = device.clock
    val dispatchers = device.dispatchers

    /** What the background work of a test follows. The graph has its own, where the sample's Viewer is logged in. */
    val session = FakeSession(SessionState.LoggedIn(VIEWER_ID))

    /** The key of each notification posted so far. */
    val posted: List<String> get() = notifier.posted.map { it.key }

    suspend fun postedThrough(): Instant? = graph.database.notificationStateDao().state()?.postedThrough

    suspend fun logIn() = graph.viewerWork.forEach { it.prepareLogin() }

    /** The step of `notifications` alone, because the others would fetch the Offline sample's Library. */
    suspend fun sync() {
        val context = SyncContext(VIEWER_ID, startedByPerson = false, firstAfterLogin = false, full = false)
        assertEquals(SyncOutcome.Done, graph.syncSteps.single { it.order == 50 }.run(context))
    }

    suspend fun airs(mediaId: Int, episode: Int, after: Duration) = graph.database.airingScheduleWriteDao()
        .upsert(listOf(AiringScheduleEntity(mediaId, episode, TestStart + after)))

    suspend fun store(media: MediaCard, progress: Int, status: MediaListStatus = MediaListStatus.CURRENT) {
        graph.database.catalogueDao().upsert(media = listOf(media))
        graph.database.libraryWriteDao().upsert(listOf(entry(media.id, status, progress)))
    }
}

/** Runs [test] for a Viewer who has just logged in, or whose login left no mark. */
@OptIn(ExperimentalPathApi::class, ExperimentalCoroutinesApi::class) // `runCurrent`.
internal fun airingTest(loggedIn: Boolean = true, test: suspend AiringTest.() -> Unit): TestResult = runTest {
    val folder = createTempDirectory("anikanso-airing")
    val device = TestDevice(
        TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
        SuspendableClock(testClock()),
        RecordingSystemNotifier(),
    )
    val graph = airingGraph(
        AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
        device,
    )
    val work = CoroutineScope(device.dispatchers.default + Job())
    try {
        graph.database.viewerWriteDao().replace(viewer)
        AiringTest(device, graph, work).run {
            if (loggedIn) logIn()
            graph.backgroundJobs.forEach { it.start() }
            // Until the jobs wait for something, with no time gone by.
            runCurrent()
            test()
        }
    } finally {
        work.cancel()
        graph.backgroundJobs.forEach { it.stop() }
        graph.database.close()
        folder.deleteRecursively()
    }
}

private fun airingGraph(appDirs: AppDirs, device: TestDevice): AiringGraph =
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
        device,
    )

/** What a test has in place of the device's own. */
internal class TestDevice(
    val dispatchers: DispatcherProvider,
    val clock: SuspendableClock,
    val notifier: RecordingSystemNotifier,
)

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

    val nextAiringNotification: NextAiringNotificationUseCase

    val airingRuns: AiringRuns

    val libraryOutbox: LibraryOutbox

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

internal const val VIEWER_ID = 7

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

internal fun anime(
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
