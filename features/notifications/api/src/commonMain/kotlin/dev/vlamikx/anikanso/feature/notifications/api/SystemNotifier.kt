// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.api

import androidx.navigation3.runtime.NavKey

/**
 * Posts the app's notifications where the system shows them (ADR-0075). Only `notifications` posts, and the Composition
 * root binds the one of each platform. None of these fails: what can't be shown, because the user doesn't allow it or
 * there is nothing to show it, is dropped.
 */
interface SystemNotifier {

    /** Shows [notification], in place of the one with its kind and key if that still shows. */
    suspend fun post(notification: SystemNotification)

    /** Takes back every notification of the [kind]. */
    suspend fun cancel(kind: NotificationKind)

    /** Takes back every notification, as a logout does. */
    suspend fun cancelAll()
}

/** What a notification is about. The system groups those of a kind, and the user can turn each kind off there. */
enum class NotificationKind {
    /** An episode of a Library anime aired. */
    Airing,

    /** Something new is in the Inbox. */
    Inbox,
}

/** One notification of the system. */
data class SystemNotification(
    val kind: NotificationKind,
    /** Names it among those of its [kind], such as a media and its episode. */
    val key: String,
    val title: String,
    val text: String,
    /** The URL of the picture beside it, or null for none. */
    val cover: String?,
    /** Whether [cover] is the picture of an adult title. It is left out while those are blurred. */
    val isAdult: Boolean,
    /** The screen that a tap opens. */
    val target: NavKey,
)
