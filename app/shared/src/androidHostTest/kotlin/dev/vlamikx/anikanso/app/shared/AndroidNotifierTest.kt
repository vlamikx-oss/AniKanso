// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Build
import android.service.notification.StatusBarNotification
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What Android gets for a notification (ADR-0075), on the oldest Android and on one that asks for the permission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S, Build.VERSION_CODES.CINNAMON_BUN])
class AndroidNotifierTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val settings = FakeDeviceSettings()

    /** The covers that were asked for. */
    private val loaded = mutableListOf<Any>()
    private var loads = true
    private var loadsFor = Duration.ZERO
    private val images = ImageLoader.Builder(context).components {
        add(
            Interceptor { chain ->
                loaded += chain.request.data
                delay(loadsFor)
                val picture = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888).asImage()
                if (loads) {
                    SuccessResult(picture, chain.request, DataSource.NETWORK)
                } else {
                    ErrorResult(null, chain.request, IllegalStateException("No network"))
                }
            },
        )
    }.build()
    private val sample = graph(offlineSample = true)
    private val notifier = AndroidNotifier(testApp(context), sample.navKeySerializers, settings) { images }

    private val episode = SystemNotification(
        kind = NotificationKind.Airing,
        key = "21-5",
        title = "One Piece",
        text = "Episode 5 aired",
        cover = "https://img.example/21.jpg",
        isAdult = false,
        target = MediaKey(21),
    )
    private val addition = episode.copy(kind = NotificationKind.Inbox, text = "Added to AniList")

    @Test
    fun `each kind has a channel at the default importance, before anything posts`() = allowedTest {
        notifier.createChannels()

        assertEquals(
            listOf(
                Triple("airing", "Airing", NotificationManager.IMPORTANCE_DEFAULT),
                Triple("inbox", "Inbox", NotificationManager.IMPORTANCE_DEFAULT),
            ),
            manager.notificationChannels.map { Triple(it.id, it.name.toString(), it.importance) }.sortedBy { it.first },
        )
    }

    @Test
    fun `a notification says what it is told, in its kind's channel`() = allowedTest {
        notifier.post(episode)

        val posted = posts().single()
        assertEquals("21-5".hashCode(), posted.id)
        assertEquals("airing", posted.notification.channelId)
        assertEquals("One Piece", posted.notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Episode 5 aired", posted.notification.extras.getString(Notification.EXTRA_TEXT))
        assertTrue(posted.notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
    }

    @Test
    fun `each kind is a group with one summary, which makes no sound`() = allowedTest {
        notifier.post(episode)
        notifier.post(episode.copy(key = "21-6"))
        notifier.post(addition)

        val groups = posts().groupBy({ it.notification.group }, { it.id })
        assertEquals(mapOf("airing" to 2, "inbox" to 1), groups.mapValues { it.value.size })
        assertEquals(listOf("airing", "inbox"), summaries().map { it.notification.group }.sorted())
        for (shown in summaries()) {
            assertEquals(shown.notification.group, shown.notification.channelId)
            assertEquals(Notification.GROUP_ALERT_CHILDREN, shown.notification.groupAlertBehavior)
        }
    }

    @Test
    fun `the same key again replaces the notification of its kind`() = allowedTest {
        notifier.post(episode)
        notifier.post(addition)
        notifier.post(episode.copy(title = "Another title"))

        val titles = posts().associate { it.notification.group to it.notification.extras.getString("android.title") }
        assertEquals(mapOf("airing" to "Another title", "inbox" to "One Piece"), titles)
    }

    @Test
    fun `the cover is the large icon`() = allowedTest {
        notifier.post(episode)

        assertNotNull(posts().single().notification.getLargeIcon())
        assertEquals(listOf<Any>("https://img.example/21.jpg"), loaded)
    }

    @Test
    fun `an adult title has no large icon while adult covers are blurred`() = allowedTest {
        notifier.post(episode.copy(isAdult = true))
        assertNull(posts().single().notification.getLargeIcon())
        assertEquals(emptyList(), loaded)

        settings.blurAdultCovers.value = false
        notifier.post(episode.copy(isAdult = true))
        assertNotNull(posts().single().notification.getLargeIcon())
    }

    @Test
    fun `a cover that is missing, can't be loaded or takes too long keeps nothing from being posted`() = allowedTest {
        notifier.post(episode.copy(key = "1", cover = null))
        loads = false
        notifier.post(episode.copy(key = "2"))
        loads = true
        loadsFor = 1.minutes
        notifier.post(episode.copy(key = "3"))

        assertEquals(listOf(null, null, null), posts().map { it.notification.getLargeIcon() })
    }

    @Test
    fun `a tap opens the deep link of its screen, which nobody can change`() = allowedTest {
        notifier.post(episode)
        notifier.post(episode.copy(key = "many", target = HomeKey))

        val taps = posts().associate { it.id to it.notification.contentIntent }
        assertEquals(setOf(true), taps.values.map { it.isImmutable }.toSet())
        val intents = taps.mapValues { shadowOf(it.value).savedIntent }
        assertEquals("$SCHEME://$HOST/media/21", intents["21-5".hashCode()]?.dataString)
        assertEquals("$SCHEME://$HOST/home", intents["many".hashCode()]?.dataString)
        for (intent in intents.values) {
            assertEquals(Intent.ACTION_VIEW to context.packageName, intent.action to intent.`package`)
        }
        assertNotEquals(taps["21-5".hashCode()], taps["many".hashCode()])
    }

    @Test
    fun `a tap on a collapsed group opens the app, which nobody can change`() = allowedTest {
        val launcher = ComponentName(context, LinkActivity::class.java)
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(launcher)
            val filter = IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            addIntentFilterForActivity(launcher, filter)
        }

        notifier.post(episode)

        val tap = summaries().single().notification.contentIntent
        assertTrue(tap.isImmutable)
        assertEquals(launcher, shadowOf(tap).savedIntent.component)
    }

    @Test
    fun `a kind is taken back without the other, and all at once`() = allowedTest {
        notifier.post(episode)
        notifier.post(episode.copy(key = "21-6"))
        notifier.post(addition)

        notifier.cancel(NotificationKind.Airing)
        assertEquals(listOf("inbox", "inbox"), manager.activeNotifications.map { it.notification.group })

        notifier.post(episode)
        notifier.cancelAll()
        assertEquals(emptyList(), manager.activeNotifications.toList())
    }

    @Test
    fun `a logout also stops the one that waits for its cover`() = runTest {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        loadsFor = 5.seconds
        val posting = launch { notifier.post(episode) }
        while (loaded.isEmpty()) delay(1.milliseconds)

        notifier.cancelAll()
        posting.join()

        assertEquals(emptyList(), manager.activeNotifications.toList())
    }

    @Test
    fun `nothing is posted or loaded while the user doesn't allow it`() = runTest {
        shadowOf(manager).setNotificationsEnabled(false)

        notifier.post(episode)

        assertEquals(emptyList(), manager.activeNotifications.toList())
        assertEquals(emptyList(), loaded)
    }

    @Test
    fun `the app posts through Android, and the Offline sample posts nothing`() = allowedTest {
        assertIs<AndroidNotifier>(graph(offlineSample = false).systemNotifier)
        assertEquals(1, sample.backgroundJobs.count { it is NotificationChannels })

        sample.systemNotifier.post(episode)

        assertEquals(emptyList(), manager.activeNotifications.toList())
    }

    private fun allowedTest(test: suspend () -> Unit): TestResult = runTest {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        test()
    }

    private fun posts(): List<StatusBarNotification> = manager.activeNotifications.filterNot { it.isSummary }

    private fun summaries(): List<StatusBarNotification> = manager.activeNotifications.filter { it.isSummary }

    private val StatusBarNotification.isSummary get() = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0

    private fun graph(offlineSample: Boolean) = createAppGraph(
        testApp(context),
        offlineSample = offlineSample,
        aniListClientId = "1",
        versionName = "0.1.0",
        versionCode = 1000,
    )
}
