// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.api

import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.flow.Flow

/**
 * The Settings that other Features read. They are kept on this device and stay after logout (ADR-0057). A Setting that
 * only one Feature reads isn't here: that Feature's own `data` keeps it.
 *
 * Each flow gives the value now, and again each time it changes, starting from its [Defaults] until the user picks. A
 * setter that fails does so with an `AppError`, and the Setting stays what it was.
 */
interface DeviceSettings {

    /** How the app's lists draw an item. */
    val listLayout: Flow<ListLayout>

    /** The language of the voice actors a character is shown with. */
    val voiceActorLanguage: Flow<VoiceActorLanguage>

    /** Whether the cover of an adult media is blurred. */
    val blurAdultCovers: Flow<Boolean>

    /** Whether a new episode posts a system notification. */
    val airingNotifications: Flow<Boolean>

    /** Whether a new notification in the Inbox posts a system notification. */
    val inboxNotifications: Flow<Boolean>

    /** Whether the app has asked for the system's notification permission. It asks once, whoever logs in later. */
    val notificationPermissionAsked: Flow<Boolean>

    suspend fun setListLayout(layout: ListLayout): Result<Unit>

    suspend fun setVoiceActorLanguage(language: VoiceActorLanguage): Result<Unit>

    suspend fun setBlurAdultCovers(blur: Boolean): Result<Unit>

    suspend fun setAiringNotifications(on: Boolean): Result<Unit>

    suspend fun setInboxNotifications(on: Boolean): Result<Unit>

    suspend fun setNotificationPermissionAsked(asked: Boolean): Result<Unit>

    /** What each Setting is until the user picks. */
    object Defaults {
        val LIST_LAYOUT = ListLayout.Standard
        val VOICE_ACTOR_LANGUAGE = VoiceActorLanguage.JAPANESE
        const val BLUR_ADULT_COVERS = true
        const val AIRING_NOTIFICATIONS = true
        const val INBOX_NOTIFICATIONS = true
        const val NOTIFICATION_PERMISSION_ASKED = false
    }
}
