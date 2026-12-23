// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings.Defaults
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

/** Keeps the device Settings in the app's settings file, through [store]. */
@ContributesBinding(AppScope::class)
@Inject
internal class DeviceSettingsImpl(private val store: SettingsStore) : DeviceSettings {

    override val listLayout: Flow<ListLayout> = store.value(ListLayoutSetting)
    override val voiceActorLanguage: Flow<VoiceActorLanguage> = store.value(VoiceActorLanguageSetting)
    override val blurAdultCovers: Flow<Boolean> = store.value(BlurAdultCovers)
    override val airingNotifications: Flow<Boolean> = store.value(AiringNotifications)
    override val inboxNotifications: Flow<Boolean> = store.value(InboxNotifications)
    override val notificationPermissionAsked: Flow<Boolean> = store.value(NotificationPermissionAsked)

    override suspend fun setListLayout(layout: ListLayout) = store.set(ListLayoutSetting, layout)

    override suspend fun setVoiceActorLanguage(language: VoiceActorLanguage) =
        store.set(VoiceActorLanguageSetting, language)

    override suspend fun setBlurAdultCovers(blur: Boolean) = store.set(BlurAdultCovers, blur)

    override suspend fun setAiringNotifications(on: Boolean) = store.set(AiringNotifications, on)

    override suspend fun setInboxNotifications(on: Boolean) = store.set(InboxNotifications, on)

    override suspend fun setNotificationPermissionAsked(asked: Boolean) = store.set(NotificationPermissionAsked, asked)
}

private val ListLayoutSetting = Setting(
    name = "list_layout",
    default = Defaults.LIST_LAYOUT,
    storedValues = mapOf(
        ListLayout.Standard to "standard",
        ListLayout.Compact to "compact",
    ),
)

private val VoiceActorLanguageSetting = Setting(
    name = "voice_actor_language",
    default = Defaults.VOICE_ACTOR_LANGUAGE,
    storedValues = mapOf(
        VoiceActorLanguage.JAPANESE to "japanese",
        VoiceActorLanguage.ENGLISH to "english",
        VoiceActorLanguage.KOREAN to "korean",
        VoiceActorLanguage.ITALIAN to "italian",
        VoiceActorLanguage.SPANISH to "spanish",
        VoiceActorLanguage.PORTUGUESE to "portuguese",
        VoiceActorLanguage.FRENCH to "french",
        VoiceActorLanguage.GERMAN to "german",
        VoiceActorLanguage.HEBREW to "hebrew",
        VoiceActorLanguage.HUNGARIAN to "hungarian",
    ),
)

private val BlurAdultCovers = switch("blur_adult_covers", Defaults.BLUR_ADULT_COVERS)

private val AiringNotifications = switch("airing_notifications", Defaults.AIRING_NOTIFICATIONS)

private val InboxNotifications = switch("inbox_notifications", Defaults.INBOX_NOTIFICATIONS)

private val NotificationPermissionAsked =
    switch("notification_permission_asked", Defaults.NOTIFICATION_PERMISSION_ASKED)

/** A Setting that is on or off. */
internal fun switch(name: String, default: Boolean) =
    Setting(name = name, default = default, storedValues = mapOf(true to "on", false to "off"))
