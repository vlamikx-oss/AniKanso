// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.InMemorySettingsFile
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceSettingsImplTest {

    private val file = InMemorySettingsFile()

    /** A device Setting: its default, and each value with the string that stands for it under [name] in the file. */
    private class Case<T>(
        val name: String,
        val default: T,
        val storedValues: Map<T, String>,
        val read: (DeviceSettings) -> Flow<T>,
        val write: suspend DeviceSettings.(T) -> Result<Unit>,
    )

    private val onOrOff = mapOf(true to "on", false to "off")

    // The names and strings are in the file of every installed app, so a change that breaks this table loses choices.
    private val cases = listOf(
        Case(
            name = "list_layout",
            default = ListLayout.Standard,
            storedValues = mapOf(ListLayout.Standard to "standard", ListLayout.Compact to "compact"),
            read = { it.listLayout },
            write = { setListLayout(it) },
        ),
        Case(
            name = "voice_actor_language",
            default = VoiceActorLanguage.JAPANESE,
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
            read = { it.voiceActorLanguage },
            write = { setVoiceActorLanguage(it) },
        ),
        Case("blur_adult_covers", true, onOrOff, { it.blurAdultCovers }, { setBlurAdultCovers(it) }),
        Case("airing_notifications", true, onOrOff, { it.airingNotifications }, { setAiringNotifications(it) }),
        Case("inbox_notifications", true, onOrOff, { it.inboxNotifications }, { setInboxNotifications(it) }),
        Case(
            name = "notification_permission_asked",
            default = false,
            storedValues = onOrOff,
            read = { it.notificationPermissionAsked },
            write = { setNotificationPermissionAsked(it) },
        ),
    )

    @Test
    fun eachSettingHasItsDefaultUntilTheUserPicks() = runTest {
        for (case in cases) assertEquals<Any?>(case.default, readBack(case), case.name)
    }

    @Test
    fun eachPickIsStoredUnderItsOwnNameAndReadBackAfterARestart() = runTest {
        for (case in cases) checkEachPick(case)
    }

    @Test
    fun aPickLeavesTheOtherSettingsAlone() = runTest {
        file.withStore { store -> DeviceSettingsImpl(store).setAiringNotifications(false).getOrThrow() }

        for (case in cases.filterNot { it.name == "airing_notifications" }) {
            assertEquals<Any?>(case.default, readBack(case), case.name)
        }
    }

    @Test
    fun aStoredValueThisVersionDoesNotKnowReadsAsTheDefault() = runTest {
        for (case in cases) {
            // What a newer version of the app could have written.
            file.withStore { store -> store.set(raw(case.name), "from a newer version").getOrThrow() }

            assertEquals<Any?>(case.default, readBack(case), case.name)
        }
    }

    private suspend fun <T> checkEachPick(case: Case<T>) {
        for ((value, stored) in case.storedValues) {
            file.withStore { store -> case.write(DeviceSettingsImpl(store), value).getOrThrow() }

            assertEquals(value, readBack(case), case.name)
            assertEquals(stored, file.withStore { store -> store.value(raw(case.name)).first() }, case.name)
        }
    }

    private suspend fun <T> readBack(case: Case<T>): T =
        file.withStore { store -> case.read(DeviceSettingsImpl(store)).first() }

    /** The string in the file under [name], as it is. */
    private fun raw(name: String) = Setting(name = name, default = "", encode = { it }, decode = { it })
}
