// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import kotlin.test.Test
import kotlin.test.assertEquals

/** The settings, driven by the keyboard alone. On the JVM they run with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenTest {

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for this tag, so it is spelled out here. */
    @Test
    fun theScreenHasTheTagTheSmokeTestWaitsFor() = runComposeUiTest {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                SettingsScreen(state = SettingsState(theme = ThemeSetting.System), onEvent = {})
            }
        }

        onNodeWithTag("settings-screen").assertIsDisplayed()
    }

    @Test
    fun theKeyboardAloneLeavesAndPicksATheme() = runComposeUiTest {
        val events = mutableListOf<SettingsEvent>()
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                // The app's root, which moves the focus with the arrow keys.
                KeyboardShortcutRoot(actions = emptyMap()) {
                    SettingsScreen(state = SettingsState(theme = ThemeSetting.System), onEvent = { events += it })
                }
            }
        }

        onRoot().performKeyInput {
            // The back button.
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            // The first theme, then the one below it.
            pressKey(Key.Tab)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
            pressKey(Key.DirectionDown)
            pressKey(Key.Spacebar)
        }

        assertEquals(
            listOf(
                SettingsEvent.BackClicked,
                SettingsEvent.ThemePicked(ThemeSetting.Light),
                SettingsEvent.ThemePicked(ThemeSetting.Dark),
            ),
            events,
        )
    }
}
