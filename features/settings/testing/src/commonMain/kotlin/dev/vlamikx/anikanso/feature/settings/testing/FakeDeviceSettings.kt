// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.testing

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings.Defaults
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Keeps the device Settings in memory. A test picks where one starts by setting its flow's value, and reads there what
 * the code under test picked. While [failure] is set, every setter fails with it and changes nothing.
 */
class FakeDeviceSettings(var failure: AppError? = null) : DeviceSettings {

    override val listLayout = MutableStateFlow(Defaults.LIST_LAYOUT)
    override val voiceActorLanguage = MutableStateFlow(Defaults.VOICE_ACTOR_LANGUAGE)
    override val blurAdultCovers = MutableStateFlow(Defaults.BLUR_ADULT_COVERS)
    override val airingNotifications = MutableStateFlow(Defaults.AIRING_NOTIFICATIONS)
    override val inboxNotifications = MutableStateFlow(Defaults.INBOX_NOTIFICATIONS)
    override val notificationPermissionAsked = MutableStateFlow(Defaults.NOTIFICATION_PERMISSION_ASKED)

    override suspend fun setListLayout(layout: ListLayout) = listLayout.set(layout)

    override suspend fun setVoiceActorLanguage(language: VoiceActorLanguage) = voiceActorLanguage.set(language)

    override suspend fun setBlurAdultCovers(blur: Boolean) = blurAdultCovers.set(blur)

    override suspend fun setAiringNotifications(on: Boolean) = airingNotifications.set(on)

    override suspend fun setInboxNotifications(on: Boolean) = inboxNotifications.set(on)

    override suspend fun setNotificationPermissionAsked(asked: Boolean) = notificationPermissionAsked.set(asked)

    private fun <T> MutableStateFlow<T>.set(picked: T): Result<Unit> {
        failure?.let { return Result.failure(it) }
        value = picked
        return Result.success(Unit)
    }
}
