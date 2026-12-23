// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.testing.InMemorySettingsFile
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsRepositoryImplTest {

    private val file = InMemorySettingsFile()

    @Test
    fun theThemeFollowsTheSystemUntilTheUserPicksOne() = runTest {
        val theme = file.withStore { store -> SettingsRepositoryImpl(store).theme().first() }

        assertEquals(ThemeSetting.System, theme)
    }

    @Test
    fun thePickedThemeIsTheThemeRightAway() = runTest {
        file.withStore { store ->
            val repository = SettingsRepositoryImpl(store)

            repository.setTheme(ThemeSetting.Dark).getOrThrow()

            assertEquals(ThemeSetting.Dark, repository.theme().first())
        }
    }

    @Test
    fun eachThemeIsStillPickedAfterARestart() = runTest {
        for (picked in listOf(ThemeSetting.Dark, ThemeSetting.Light, ThemeSetting.System)) {
            file.withStore { store -> SettingsRepositoryImpl(store).setTheme(picked).getOrThrow() }

            val afterRestart = file.withStore { store -> SettingsRepositoryImpl(store).theme().first() }

            assertEquals(picked, afterRestart)
        }
    }

    @Test
    fun aThemeThisVersionDoesNotKnowFollowsTheSystem() = runTest {
        // What a newer version of the app could have written, under the key the file has always used.
        file.withStore { store -> store.set(raw("theme"), "sepia").getOrThrow() }

        val theme = file.withStore { store -> SettingsRepositoryImpl(store).theme().first() }

        assertEquals(ThemeSetting.System, theme)
    }

    @Test
    fun theColourIsTheWallpapersUntilTheUserPicksOne() = runTest {
        val color = file.withStore { store -> SettingsRepositoryImpl(store).color().first() }

        assertEquals(ColorSetting.Wallpaper, color)
    }

    // The names are in the file of every installed app, so a change that breaks this table loses choices.
    @Test
    fun eachColourIsStoredUnderItsOwnNameAndStillPickedAfterARestart() = runTest {
        val storedNames = mapOf(
            ColorSetting.Wallpaper to "wallpaper",
            ColorSetting.Vermilion to "vermilion",
            ColorSetting.Red to "red",
            ColorSetting.Orange to "orange",
            ColorSetting.Yellow to "yellow",
            ColorSetting.Green to "green",
            ColorSetting.Teal to "teal",
            ColorSetting.Blue to "blue",
            ColorSetting.Purple to "purple",
            ColorSetting.Pink to "pink",
        )
        assertEquals(ColorSetting.entries.toSet(), storedNames.keys)

        for ((picked, name) in storedNames) {
            file.withStore { store -> SettingsRepositoryImpl(store).setColor(picked).getOrThrow() }

            assertEquals(picked, file.withStore { store -> SettingsRepositoryImpl(store).color().first() })
            assertEquals(name, file.withStore { store -> store.value(raw("color")).first() })
        }
    }

    @Test
    fun aColourThisVersionDoesNotKnowIsTheWallpapers() = runTest {
        file.withStore { store -> store.set(raw("color"), "chartreuse").getOrThrow() }

        val color = file.withStore { store -> SettingsRepositoryImpl(store).color().first() }

        assertEquals(ColorSetting.Wallpaper, color)
    }

    @Test
    fun pureBlackIsOffUntilTheUserTurnsItOnAndStaysOnAfterARestart() = runTest {
        assertEquals(false, file.withStore { store -> SettingsRepositoryImpl(store).pureBlack().first() })

        file.withStore { store -> SettingsRepositoryImpl(store).setPureBlack(true).getOrThrow() }

        assertEquals(true, file.withStore { store -> SettingsRepositoryImpl(store).pureBlack().first() })
        assertEquals("on", file.withStore { store -> store.value(raw("pure_black")).first() })
    }

    @Test
    fun aPickLeavesTheOtherSettingsAlone() = runTest {
        file.withStore { store ->
            val repository = SettingsRepositoryImpl(store)
            repository.setTheme(ThemeSetting.Dark).getOrThrow()
            repository.setColor(ColorSetting.Teal).getOrThrow()
            repository.setPureBlack(true).getOrThrow()

            assertEquals(ThemeSetting.Dark, repository.theme().first())
            assertEquals(ColorSetting.Teal, repository.color().first())
        }
    }

    /** The string in the file under [name], as it is. */
    private fun raw(name: String) = Setting(name = name, default = "", encode = { it }, decode = { it })
}
