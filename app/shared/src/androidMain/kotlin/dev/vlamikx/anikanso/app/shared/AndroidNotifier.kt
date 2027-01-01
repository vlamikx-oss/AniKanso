// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import dev.vlamikx.anikanso.app.shared.generated.resources.Res
import dev.vlamikx.anikanso.app.shared.generated.resources.notifications_airing
import dev.vlamikx.anikanso.app.shared.generated.resources.notifications_inbox
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.modules.SerializersModule
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

/**
 * Posts through Android's [NotificationManagerCompat], with a channel and a group for each kind (ADR-0075). A tap opens
 * the app on the deep link of the notification's screen. [images] loads the covers.
 */
class AndroidNotifier(
    private val app: AndroidApp,
    navKeySerializers: Set<SerializersModule>,
    private val settings: DeviceSettings,
    private val images: () -> ImageLoader,
) : SystemNotifier {

    private val context = app.context
    private val manager = NotificationManagerCompat.from(context)

    /** How often notifications were taken back. One that was waiting for its cover meanwhile isn't shown any more. */
    private val cancels = AtomicInteger()
    private val links by lazy { DeepLinkCodec(navKeySerializers) }

    /** Makes the channels, which the user finds in Android's settings from then on, or names them in a new language. */
    suspend fun createChannels() = manager.createNotificationChannelsCompat(
        NotificationKind.entries.map { kind ->
            NotificationChannelCompat.Builder(kind.channel, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(getString(kind.label))
                .build()
        },
    )

    override suspend fun post(notification: SystemNotification) {
        if (!manager.areNotificationsEnabled()) return
        val cancelsBefore = cancels.get()
        createChannels()
        val kind = notification.kind
        val id = notification.key.hashCode()
        val posted = builder(kind)
            .setContentTitle(notification.title)
            .setContentText(notification.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.text))
            .setLargeIcon(largeIcon(notification))
            .setContentIntent(opening(notification, id))
            .setAutoCancel(true)
            // The same one again, such as with a new text, makes no sound.
            .setOnlyAlertOnce(true)
            .build()
        val label = getString(kind.label)
        val summary = builder(kind)
            .setContentTitle(label)
            .setStyle(NotificationCompat.InboxStyle().setSummaryText(label))
            .setGroupSummary(true)
            .setContentIntent(openingApp())
            .build()
        if (cancels.get() != cancelsBefore) return
        show(kind.channel, id, posted)
        show(kind.summaryTag, SUMMARY_ID, summary)
    }

    override suspend fun cancel(kind: NotificationKind) {
        cancels.incrementAndGet()
        manager.activeNotifications.filter { it.tag == kind.channel }.forEach { manager.cancel(it.tag, it.id) }
        manager.cancel(kind.summaryTag, SUMMARY_ID)
    }

    override suspend fun cancelAll() {
        cancels.incrementAndGet()
        manager.cancelAll()
    }

    private fun builder(kind: NotificationKind) = NotificationCompat.Builder(context, kind.channel)
        .setSmallIcon(app.notificationIcon)
        .setGroup(kind.channel)
        // The summary comes with each of them, and only they make a sound.
        .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)

    private fun show(tag: String, id: Int, notification: Notification) {
        // Asked again, because the cover took its time. Before Android 13 there is no such permission.
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        if (permission != PackageManager.PERMISSION_GRANTED) return
        manager.notify(tag, id, notification)
    }

    /** The cover, or null when there is none, when it may not show, or when it can't be loaded soon. */
    private suspend fun largeIcon(notification: SystemNotification): Bitmap? {
        val cover = notification.cover ?: return null
        if (notification.isAdult && settings.blurAdultCovers.first()) return null
        val resources = context.resources
        val request = ImageRequest.Builder(context)
            .data(cover)
            .size(
                resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width),
                resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_height),
            )
            .scale(Scale.FILL)
            // The system draws it in a process of its own.
            .allowHardware(false)
            .build()
        return withTimeoutOrNull(CoverWait) { images().execute(request).image?.toBitmap() }
    }

    /** Opens the app where it was: a collapsed group stands for several screens, and without this a tap does nothing. */
    private fun openingApp(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
            PendingIntent.getActivity(context, SUMMARY_ID, launch, PendingIntent.FLAG_IMMUTABLE)
        }

    /** Opens the app on the notification's screen, as its deep link does (ADR-0033). Nobody else can change the intent. */
    private fun opening(notification: SystemNotification, id: Int): PendingIntent {
        val link = Uri.parse("${app.deepLinkScheme}://${app.deepLinkHost}${links.encode(notification.target)}")
        val intent = Intent(Intent.ACTION_VIEW, link)
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            id,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}

/**
 * The id of the kind's channel, its group and the tag of its notifications. The user's choices for a channel are stored
 * under it, so it never changes.
 */
internal val NotificationKind.channel: String
    get() = when (this) {
        NotificationKind.Airing -> "airing"
        NotificationKind.Inbox -> "inbox"
    }

private val NotificationKind.label: StringResource
    get() = when (this) {
        NotificationKind.Airing -> Res.string.notifications_airing
        NotificationKind.Inbox -> Res.string.notifications_inbox
    }

/** A tag of its own, so that no key's hash meets [SUMMARY_ID]. */
private val NotificationKind.summaryTag: String get() = "$channel-summary"

private const val SUMMARY_ID = 0

private val CoverWait = 10.seconds
