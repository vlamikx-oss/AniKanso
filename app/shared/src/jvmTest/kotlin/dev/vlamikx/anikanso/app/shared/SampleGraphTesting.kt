// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import dev.vlamikx.anikanso.feature.auth.domain.LoginRepository
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesRepository
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Runs [test] with the app's own dependency graph on the Offline sample, and closes it after that. */
internal fun runSampleTest(test: suspend TestScope.(SampleGraph) -> Unit): TestResult = runTest {
    withSampleGraph { test(it) }
}

/** As [runSampleTest], for a test that shows the app. */
@OptIn(ExperimentalTestApi::class)
internal fun runSampleUiTest(test: ComposeUiTest.(SampleGraph) -> Unit) = withSampleGraph { graph ->
    runComposeUiTest { test(graph) }
}

/**
 * Draws the app frame by frame until [condition] holds, or fails after [AWAIT_LIMIT] of the test's clock. It lets no
 * time pass while the [graph] works, so a slow query or frame doesn't fail it. Compose's `waitUntil` goes by real time,
 * which one frame can use up: the first draws the whole app in a JVM that has just started. The limit of Compose's test
 * as a whole, a minute, is still real time.
 *
 * As much real time has to pass too. A ViewModel waits by that, as the search does until someone stops typing, and a
 * fast computer draws those frames in a second.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.await(graph: SampleGraph, condition: () -> Boolean) {
    val clockAtStart = mainClock.currentTime
    val startedAt = TimeSource.Monotonic.markNow()
    var lastIdle = TimeSource.Monotonic.markNow()
    while (true) {
        // Asked before the condition: work that ends in between may be what the test waits for.
        val isWorking = graph.dispatchers.isWorking
        if (condition()) return
        if (isWorking) {
            if (lastIdle.elapsedNow() > STUCK_AFTER) throw AssertionError("The graph works without end.")
            Thread.sleep(1)
        } else {
            val passed = (mainClock.currentTime - clockAtStart).milliseconds
            if (passed > AWAIT_LIMIT && startedAt.elapsedNow() > AWAIT_LIMIT) {
                throw AssertionError("The app has nothing left to do, and what the test waits for hasn't come.")
            }
            mainClock.advanceTimeByFrame()
            lastIdle = TimeSource.Monotonic.markNow()
        }
    }
}

@OptIn(ExperimentalPathApi::class, ExperimentalCoroutinesApi::class)
private inline fun withSampleGraph(block: (SampleGraph) -> Unit) {
    val folder = createTempDirectory("anikanso-sample")
    val dispatchers = RecordingDispatchers()
    // Every ViewModel starts its work there.
    Dispatchers.setMain(dispatchers.main)
    val cleanUp = AutoCloseable {
        Dispatchers.resetMain()
        folder.deleteRecursively()
    }
    cleanUp.use {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
            dispatchers,
        )
        AutoCloseable { graph.stopAndClose() }.use {
            // A workaround: opens the database before any screen can. Room creates the tables as it opens it. If the
            // query that does so is cancelled just then, as when a screen is left at once, Room drops the connection,
            // and a database in memory stays without tables.
            runBlocking { graph.database.useWriterConnection { } }
            block(graph)
        }
    }
}

/**
 * Cancels all that runs on the graph's [SampleGraph.dispatchers], waits for it, and only then closes the database. Room
 * doesn't wait for a query: it frees the connection under it, which can crash the whole test process. Fails if that takes
 * longer than [limit], and leaves the database open then.
 */
internal fun SampleGraph.stopAndClose(limit: Duration = 10.seconds) = runBlocking {
    // Not a child of this: one that hangs would hold up the failure too.
    val stopping = CoroutineScope(DefaultDispatcherProvider.default).async {
        dispatchers.endAll()
        // The database is in memory and has a single connection: whoever gets it knows that no query runs.
        database.useWriterConnection { }
        database.close()
    }
    if (withTimeoutOrNull(limit) { stopping.await() } == null) {
        stopping.cancel()
        throw AssertionError("The graph was still at work after $limit, so its database wasn't closed.")
    }
}

/**
 * The real dispatchers, which keep the jobs that run on them, and tell [await] whether they have work.
 *
 * The app's own scopes live as long as its process, and Compose's test ends without clearing its ViewModels, so
 * both would go on reading the database after a test.
 */
internal class RecordingDispatchers : DispatcherProvider {
    private val jobs: MutableSet<Job> = ConcurrentHashMap.newKeySet()
    private val dispatched = AtomicInteger()

    /** Whether anything runs on these or waits for a thread. What waits for a time or an event doesn't count. */
    val isWorking: Boolean get() = dispatched.get() > 0

    override val main: CoroutineDispatcher = Recording(Dispatchers.Main.immediate)
    override val default: CoroutineDispatcher = Recording(DefaultDispatcherProvider.default)
    override val io: CoroutineDispatcher = Recording(DefaultDispatcherProvider.io)

    /** Cancels every job and waits for it, and so for those that start meanwhile. */
    suspend fun endAll() {
        while (true) {
            val left = jobs.filterNot { it.isCompleted }.ifEmpty { return }
            left.forEach { it.cancel() }
            left.joinAll()
        }
    }

    private inner class Recording(private val real: CoroutineDispatcher) : CoroutineDispatcher() {

        /** Asked at each start of a coroutine, also of one that then runs in place. */
        override fun isDispatchNeeded(context: CoroutineContext): Boolean {
            context[Job]?.let(jobs::add)
            return real.isDispatchNeeded(context)
        }

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatched.incrementAndGet()
            real.dispatch(context) {
                try {
                    block.run()
                } finally {
                    dispatched.decrementAndGet()
                }
            }
        }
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

/** The desktop's graph, which also gives out its database. Get one from [runSampleTest] or [runSampleUiTest]. */
@DependencyGraph(AppScope::class, excludes = [DispatcherBindings::class])
internal interface SampleGraph : AppGraphBase {

    /** What a test runs on these ends before the database closes, as the graph's own work does. */
    val dispatchers: RecordingDispatchers

    val database: AppDatabase

    val homeRepository: HomeRepository

    val libraryRepository: LibraryRepository

    val mediaRepository: MediaRepository

    val creditsRepository: CreditsRepository

    val libraryEntryActions: LibraryEntryActions

    val libraryOutbox: LibraryOutbox

    val profileRepository: ProfileRepository

    val favouritesRepository: FavouritesRepository

    val viewerOptions: ViewerOptions

    val loginRepository: LoginRepository

    val recordedJob: RecordedJob

    @Provides
    fun dispatcherProvider(dispatchers: RecordingDispatchers): DispatcherProvider = dispatchers

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides appDirs: AppDirs,
            @Provides buildInfo: BuildInfo,
            @Provides dispatchers: RecordingDispatchers,
        ): SampleGraph
    }
}

/** The lower sections of a title, whose page is opened first: they belong to a title that is stored. */
internal suspend fun SampleGraph.sections(mediaId: Int, voiceActors: VoiceActorLanguage): MediaSections {
    mediaRepository.page(mediaId).first { it is Cached.Content && !it.refreshing }
    return mediaRepository.sections(mediaId, voiceActors)
        .filterIsInstance<Cached.Content<MediaSections>>()
        .first { !it.refreshing }.value
}

/** Who made and who produced the first anime of the sample, as its page has them. */
internal suspend fun SampleGraph.studiosOfTheFirstTitle(): List<MediaStudio> = mediaRepository.page(SampleAnime.first)
    .mapNotNull { page -> ((page as? Cached.Content)?.value as? MediaPage.Shown)?.top }
    .first().let { it.studios + it.producers }

/** Of the test's clock, and of real time. More than an animation takes, or a message without a button. */
private val AWAIT_LIMIT = 10.seconds

/** Only for work that hangs. */
private val STUCK_AFTER = 1.minutes
