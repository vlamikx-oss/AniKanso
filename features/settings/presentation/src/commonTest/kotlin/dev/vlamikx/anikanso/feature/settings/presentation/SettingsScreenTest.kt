// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import kotlin.test.Test
import kotlin.test.assertEquals

/** The settings page. On the JVM these tests run with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenTest {

    private val events = mutableListOf<SettingsEvent>()

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for this tag, so it is spelled out here. */
    @Test
    fun theScreenHasTheTagTheSmokeTestWaitsFor() = runComposeUiTest {
        show()

        onNodeWithTag("settings-screen").assertIsDisplayed()
    }

    @Test
    fun aGuestGetsTheLoginCard() = runComposeUiTest {
        show()

        onNodeWithText("Your AniList account").assertIsDisplayed()
        onNodeWithText("Log in to sync your Library and change your AniList options.").assertIsDisplayed()
        onNodeWithText("Log in with AniList").performClick()

        assertEquals(listOf<SettingsEvent>(SettingsEvent.LogInClicked), events)
    }

    @Test
    fun someoneLoggedInGetsNoLoginCard() = runComposeUiTest {
        show(guest = false)

        onNodeWithText("Appearance").assertIsDisplayed()
        onNodeWithText("Log in with AniList").assertDoesNotExist()
    }

    /** Each stored colour, and the swatch that is picked with and without the wallpaper's colours. */
    @Test
    fun wallpaperIsOfferedOnlyWithDynamicColourAndShowsAsVermilionWithoutIt() = runComposeUiTest {
        val accents = listOf("Red", "Orange", "Yellow", "Green", "Teal", "Blue", "Purple", "Pink")
        val withDynamicColor = listOf("Wallpaper", "Vermilion") + accents
        val withoutDynamicColor = listOf("Vermilion") + accents
        val cases = ColorSetting.entries.flatMapIndexed { index, stored ->
            listOf(
                Triple(stored, Wallpaper, withDynamicColor[index]),
                Triple(stored, null, if (stored == ColorSetting.Wallpaper) "Vermilion" else withDynamicColor[index]),
            )
        }
        val shown = mutableStateOf(cases.first())
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                SettingsScreen(
                    SettingsState(guest = false, choices = DefaultChoices.copy(color = shown.value.first)),
                    onEvent = {},
                    wallpaper = shown.value.second,
                )
            }
        }

        for (case in cases) {
            shown.value = case
            waitForIdle()

            val swatches = onAllNodes(isSwatch).fetchSemanticsNodes()
            val names = swatches.map { it.config[SemanticsProperties.ContentDescription].single() }
            val picked = names.filterIndexed { index, _ -> swatches[index].config[SemanticsProperties.Selected] }
            assertEquals(if (case.second == null) withoutDynamicColor else withDynamicColor, names, "$case")
            assertEquals(listOf(case.third), picked, "$case")
        }
    }

    @Test
    fun eachChoiceIsReported() = runComposeUiTest {
        show()

        onNodeWithText("Dark").performScrollTo().performClick()
        onNode(hasContentDescription("Purple")).performScrollTo().performClick()
        onNodeWithText("Pure black").performScrollTo().performClick()
        onNodeWithText("Compact").performScrollTo().performClick()

        assertEquals(
            listOf(
                SettingsEvent.ThemePicked(ThemeSetting.Dark),
                SettingsEvent.ColorPicked(ColorSetting.Purple),
                SettingsEvent.PureBlackSwitched(on = true),
                SettingsEvent.ListLayoutPicked(ListLayout.Compact),
            ),
            events,
        )
    }

    @Test
    fun pureBlackIsDisabledOnlyWhileTheThemeIsLight() = runComposeUiTest {
        val theme = mutableStateOf(ThemeSetting.System)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                SettingsScreen(
                    SettingsState(guest = false, choices = DefaultChoices.copy(theme = theme.value)),
                    onEvent = {},
                )
            }
        }

        onNodeWithText("Pure black").assertIsEnabled()
        theme.value = ThemeSetting.Dark
        onNodeWithText("Pure black").assertIsEnabled()
        theme.value = ThemeSetting.Light
        onNodeWithText("Pure black").assertIsNotEnabled()
    }

    @Test
    fun theVoiceActorLanguageIsPickedFromAMenuOfTen() = runComposeUiTest {
        show()

        onNodeWithText("Voice actor language").performScrollTo().performClick()

        val languages = listOf(
            "Japanese", "English", "Korean", "Italian", "Spanish",
            "Portuguese", "French", "German", "Hebrew", "Hungarian",
        )
        assertEquals(languages, menuItems())
        onNode(hasTextInMenu("Japanese")).assertIsSelected()

        onNode(hasTextInMenu("Hungarian")).performScrollTo().performClick()

        assertEquals(
            listOf<SettingsEvent>(SettingsEvent.VoiceActorLanguagePicked(VoiceActorLanguage.HUNGARIAN)),
            events,
        )
        onAllNodesWithText("Hungarian").fetchSemanticsNodes().let { assertEquals(0, it.size, "the menu is still open") }
    }

    @Test
    fun theKeyboardAloneReachesEverySettingAndLeaves() = runComposeUiTest {
        show(guest = false, wallpaper = null)

        onRoot().performKeyInput {
            // The back button.
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            // The first theme, then the one below it.
            pressKey(Key.Tab)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
            // Past Dark to the first swatch, then the one beside it.
            pressKey(Key.Tab)
            pressKey(Key.Tab)
            pressKey(Key.DirectionRight)
            pressKey(Key.Spacebar)
            // Past the other seven accents to the switch, and to the list layouts.
            repeat(8) { pressKey(Key.Tab) }
            pressKey(Key.Spacebar)
            pressKey(Key.Tab)
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            // The menu.
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
        waitForIdle()

        assertEquals(10, menuItems().size)
        onNode(isPopup()).performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()
        assertEquals(emptyList(), menuItems())
        assertEquals(
            listOf(
                SettingsEvent.BackClicked,
                SettingsEvent.ThemePicked(ThemeSetting.Light),
                SettingsEvent.ColorPicked(ColorSetting.Red),
                SettingsEvent.PureBlackSwitched(on = true),
                SettingsEvent.ListLayoutPicked(ListLayout.Compact),
                SettingsEvent.VoiceActorLanguagePicked(VoiceActorLanguage.ENGLISH),
            ),
            events,
        )
    }

    private fun ComposeUiTest.show(guest: Boolean = true, wallpaper: Color? = Wallpaper) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            // The app's root, which moves the focus with the arrow keys.
            KeyboardShortcutRoot(actions = emptyMap()) {
                SettingsScreen(SettingsState(guest, DefaultChoices), onEvent = { events += it }, wallpaper = wallpaper)
            }
        }
    }

    private fun hasTextInMenu(text: String) = hasText(text) and
        hasAnyAncestor(isPopup())

    private fun ComposeUiTest.menuItems(): List<String> = onAllNodes(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Text) and
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected) and
            hasAnyAncestor(isPopup()),
    ).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].single().text }
}

private val Wallpaper = Color.Cyan

/** A swatch: a radio button with a name but no text. */
private val isSwatch = SemanticsMatcher("is a swatch") { node ->
    node.config.getOrNull(SemanticsProperties.Selected) != null &&
        node.config.getOrNull(SemanticsProperties.ContentDescription) != null &&
        node.config.getOrNull(SemanticsProperties.Text) == null
}
