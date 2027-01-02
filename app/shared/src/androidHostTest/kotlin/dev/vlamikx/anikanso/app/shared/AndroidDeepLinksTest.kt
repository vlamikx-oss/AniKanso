// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.credits.api.StudioKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.library.api.LibraryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.profile.api.ProfileKey
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The deep links of an activity that the system recreates, before and after the app has drawn anything. The app is the
 * real one, on plain pages instead of the Features' screens, and it is empty until a test calls [LinkApp.start].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class AndroidDeepLinksTest {

    private var running: ActivityController<LinkActivity>? = null

    /** Frames wait for the clock, which [idle] moves, so an animation can't keep the main thread busy. */
    @BeforeTest
    fun pauseFrames() = ShadowChoreographer.setPaused(true)

    @BeforeTest
    fun newApp() {
        app = LinkApp(RuntimeEnvironment.getApplication())
    }

    /** Compose's dispatcher is the process's, so what a test leaves waiting in it would stop the next one's app. */
    @AfterTest
    fun closeApp() {
        running?.pause()?.stop()?.destroy()
        idle()
    }

    @Test
    fun `a link that starts the app survives a recreation before the first frame`() {
        val activity = open(link("/settings")).recreated()
        assertEquals(emptyList(), app.shown, "nothing is drawn yet")

        app.start()

        assertEquals(listOf<NavKey>(SettingsKey, HomeKey), activity.wayBack())
    }

    @Test
    fun `it survives the end of the process before the first frame`() {
        val activity = open(link("/settings")).afterProcessDeath()

        app.start()

        assertEquals(listOf<NavKey>(SettingsKey, HomeKey), activity.wayBack())
    }

    @Test
    fun `it opens once, however often the activity starts again after that`() {
        app.start()
        var activity = open(link("/settings")).recreated().recreated()
        assertEquals(listOf<NavKey>(SettingsKey, HomeKey), activity.wayBack())

        activity = activity.recreated()
        assertEquals(listOf<NavKey>(HomeKey), app.shown)

        activity.afterProcessDeath()
        assertEquals(listOf<NavKey>(HomeKey), app.shown)
    }

    @Test
    fun `a link that arrives before the first frame survives a recreation too`() {
        val activity = open(link("/library")).newIntent(link("/settings")).recreated()

        app.start()

        assertEquals(listOf<NavKey>(SettingsKey, LibraryKey, HomeKey), activity.wayBack())
    }

    /** The system then restores the activity, with its back stacks, and gives it the link as a new intent. */
    @Test
    fun `a link that starts the app's process again survives an early recreation and opens once`() {
        app.start()
        var activity = open(link("/library"))
        app.stop()
        activity = activity.afterProcessDeath().newIntent(link("/settings")).recreated().afterProcessDeath()

        app.start()
        assertEquals(listOf<NavKey>(SettingsKey, LibraryKey, HomeKey), activity.wayBack())

        activity.recreated()
        assertEquals(listOf<NavKey>(HomeKey), app.shown)
    }

    @Test
    fun `a link that arrives while the app runs opens once`() {
        app.start()
        val activity = open(Intent(Intent.ACTION_MAIN)).newIntent(link("/settings"))
        idle()
        assertEquals(listOf<NavKey>(SettingsKey, HomeKey), activity.wayBack())

        activity.recreated()

        assertEquals(listOf<NavKey>(HomeKey), app.shown)
    }

    @Test
    fun `an anilist_co link starts the app on its page, above Home`() {
        app.start()

        val activity = open(view("https://anilist.co/anime/21/One-Piece/characters"))

        assertEquals(listOf<NavKey>(MediaKey(21), HomeKey), activity.wayBack())
    }

    @Test
    fun `an anilist_co link that arrives while the app runs opens on the current back stack, once`() {
        app.start()
        val activity = open(link("/library"))

        activity.newIntent(view("https://anilist.co/studio/18/Toei-Animation"))
        activity.newIntent(view("https://anilist.co/studio/18"))

        assertEquals(listOf<NavKey>(StudioKey(18), LibraryKey, HomeKey), activity.wayBack())
    }

    @Test
    fun `an anilist_co link without a page of ours leaves the app where it is`() {
        app.start()
        val activity = open(link("/library"))

        activity.newIntent(view("https://anilist.co/anime/One-Piece"))

        assertEquals(listOf<NavKey>(LibraryKey, HomeKey), activity.wayBack())
    }

    @Test
    fun `a tap on a notification opens its screen, above where the user was`() {
        app.start()
        val activity = open(link("/library"))

        activity.newIntent(tapOnNotification(target = MediaKey(21)))

        assertEquals(listOf<NavKey>(MediaKey(21), LibraryKey, HomeKey), activity.wayBack())
    }

    /** "Open on AniList" would only come back to this app otherwise, once it opens the site's links. */
    @Test
    fun `a page of AniList opens in the browser, and other links wherever Android says`() {
        app.start()
        val activity = open(Intent(Intent.ACTION_MAIN))

        // The app claims both, and has a page only for the first.
        for (page in listOf("https://anilist.co/anime/21", "https://anilist.co/anime/One-Piece")) {
            app.uriHandler.openUri(page)
            val claimed = shadowOf(activity.get()).nextStartedActivity
            assertEquals(page, claimed.dataString)
            assertEquals("https:", claimed.selector?.dataString)
        }

        app.uriHandler.openUri("https://www.youtube.com/watch?v=1")
        val other = shadowOf(activity.get()).nextStartedActivity
        assertEquals("https://www.youtube.com/watch?v=1", other.dataString)
        assertNull(other.selector)
    }

    /** As `LoginRedirectActivity` does: the intent that brings the app back links nowhere. */
    @Test
    fun `the way back from a login neither opens a page nor loses the link`() {
        val activity = open(link("/settings")).newIntent(Intent()).recreated()

        app.start()

        assertEquals(listOf<NavKey>(SettingsKey, HomeKey), activity.wayBack())
    }

    @Test
    fun `a login's return link opens nothing, and the activity doesn't keep it`() {
        val redirect = Intent(Intent.ACTION_VIEW, Uri.parse("$SCHEME://auth#access_token=made-up"))
        val activity = open(Intent(Intent.ACTION_MAIN)).newIntent(redirect)
        assertEquals(null, activity.get().intent.data)

        activity.recreated()
        app.start()

        assertEquals(listOf<NavKey>(HomeKey), app.shown)
    }

    @Test
    fun `the app opened again from recents doesn't follow its old link`() {
        app.start()

        open(link("/settings").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).recreated()

        assertEquals(listOf<NavKey>(HomeKey), app.shown)
    }

    /** Posts a notification, and gives the intent that Android starts the app with once it is tapped. */
    private fun tapOnNotification(target: NavKey): Intent {
        val context = RuntimeEnvironment.getApplication()
        val notifier = AndroidNotifier(testApp(context), app.graph.navKeySerializers, FakeDeviceSettings()) {
            error("It has no cover")
        }
        val notification = SystemNotification(
            NotificationKind.Airing,
            key = "21-5",
            title = "One Piece",
            text = "Episode 5 aired",
            cover = null,
            isAdult = false,
            target = target,
        )
        runBlocking { notifier.post(notification) }
        val posted = context.getSystemService(NotificationManager::class.java).activeNotifications
        val tap = posted.firstNotNullOf { it.notification.contentIntent }
        return shadowOf(tap).savedIntent
    }

    private fun link(path: String) = view("$SCHEME://$HOST$path")

    private fun view(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    private fun open(intent: Intent, saved: Bundle? = null): ActivityController<LinkActivity> {
        val controller = Robolectric.buildActivity(LinkActivity::class.java, intent)
        running = if (saved == null) controller.setup() else controller.setup(saved)
        idle()
        return controller
    }

    /** What a rotation does: a new activity gets the intent and the saved state of the old one. */
    private fun ActivityController<LinkActivity>.recreated(): ActivityController<LinkActivity> {
        val saved = Bundle()
        pause().stop().saveInstanceState(saved).destroy()
        idle()
        return open(intent, saved)
    }

    /** To the activity the end of the process is no different. [LinkApp.stop] is the rest of it. */
    private fun ActivityController<LinkActivity>.afterProcessDeath() = recreated()

    /** The screen that is open, and those that Back leads to. */
    private fun ActivityController<LinkActivity>.wayBack(): List<NavKey> = buildList {
        idle()
        add(app.shown.single())
        while (last() != HomeKey) {
            get().onBackPressedDispatcher.onBackPressed()
            idle()
            add(app.shown.single())
        }
    }
}

/** What the activities of a test show. It is the process's, as the graph is, so it outlives them. */
private lateinit var app: LinkApp

private class LinkApp(context: Context) {

    private var started = CompletableDeferred<Unit>()

    /** The screens drawn right now. */
    val shown = mutableListOf<NavKey>()

    /** What opens a link outside the app. */
    lateinit var uriHandler: UriHandler
        private set

    private val sample = createAppGraph(
        testApp(context),
        offlineSample = true,
        aniListClientId = "1",
        versionName = "0.1.0",
        versionCode = 1000,
    )

    val graph: AppGraphBase = object : AppGraphBase by sample {
        override val entryInstallers = setOf(
            EntryInstaller {
                entry<HomeKey> { key -> Page(key) }
                entry<DiscoverKey> { key -> Page(key) }
                entry<ProfileKey> { key -> Page(key) }
                entry<LibraryKey> { key -> Page(key) }
                entry<SettingsKey> { key -> Page(key) }
                entry<MediaKey> { key -> Page(key) }
                entry<StudioKey> { key -> Page(key) }
            },
        )

        override val session = object : Session by FakeSession() {
            override suspend fun awaitState(): SessionState {
                started.await()
                return state.value
            }
        }

        override val settingsRepository = object : SettingsRepository by sample.settingsRepository {
            override fun theme() = flowOf(ThemeSetting.System)
            override fun color() = flowOf(ColorSetting.Vermilion)
            override fun pureBlack() = flowOf(false)
        }
    }

    /** The Session is known, so there is something to draw from now on. */
    fun start() {
        started.complete(Unit)
        idle()
    }

    /** The Session has to be read again, as in a new process. */
    fun stop() {
        started = CompletableDeferred()
    }

    @Composable
    private fun Page(key: NavKey) {
        uriHandler = LocalUriHandler.current
        DisposableEffect(key) {
            shown += key
            onDispose { shown -= key }
        }
    }
}

/** Does with its intents what `MainActivity` does. */
class LinkActivity : ComponentActivity() {

    private lateinit var deepLinks: AndroidDeepLinks

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLinks = AndroidDeepLinks(this, app.graph, SCHEME, HOST)
        setContent { App(app.graph, deepLinks) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deepLinks.arrived(intent)
    }
}

/** Runs two seconds, longer than one screen takes to replace another. A paused frame needs a step of the clock each. */
private fun idle() = repeat(FRAMES) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME_MILLIS)) }

private const val FRAMES = 125
private const val FRAME_MILLIS = 16L
