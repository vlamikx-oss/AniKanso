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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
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
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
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

    @Test
    fun accountComesFirstWithEveryOption() = runComposeUiTest {
        showViewer(DefaultViewer.copy(keptWithoutKeyring = true))

        val headings = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].single().text }
        assertEquals(listOf("Account", "Title language", "Staff and character names", "Appearance"), headings.take(4))
        onNodeWithText("Logged in as Kansou").assertIsDisplayed()
        onNodeWithText("Stored without a keyring on this computer").assertExists()
        onNodeWithText("English").assertIsSelected()
        onNodeWithText("Family name first · Mori Haruka").assertIsSelected()
        onNodeWithText("Out of 10, one decimal · 8.5").assertExists()
        onNodeWithText("Your scores stay the same; they show in the new format.").assertExists()
        onNodeWithText("Show adult content").assertIsOn()
        onNodeWithText("Blur adult covers").assertIsOn()
    }

    @Test
    fun eachPickInAccountIsReported() = runComposeUiTest {
        showViewer(DefaultViewer)

        onNodeWithText("Native").performScrollTo().performClick()
        onNodeWithText("Given name first · Haruka Mori").performScrollTo().performClick()
        onNodeWithText("Score format").performScrollTo().performClick()
        val formats = listOf(
            "Out of 100 · 85",
            "Out of 10, one decimal · 8.5",
            "Out of 10 · 8",
            "Five stars · 4 stars",
            "Three smileys · Liked",
        )
        assertEquals(formats, menuItems())
        onNode(hasTextInMenu("Five stars · 4 stars")).performClick()
        onNodeWithText("Show adult content").performScrollTo().performClick()
        onNodeWithText("Blur adult covers").performScrollTo().performClick()
        onNodeWithText("More settings on AniList").performScrollTo().performClick()
        onNodeWithText("Log out").performScrollTo().performClick()

        assertEquals(
            listOf(
                SettingsEvent.OptionPicked(ViewerOption.Titles(TitleLanguage.NATIVE)),
                SettingsEvent.OptionPicked(ViewerOption.Names(StaffNameLanguage.ROMAJI_WESTERN)),
                SettingsEvent.OptionPicked(ViewerOption.Scores(ScoreFormat.POINT_5)),
                SettingsEvent.OptionPicked(ViewerOption.AdultContent(shown = false)),
                SettingsEvent.BlurAdultCoversSwitched(on = false),
                SettingsEvent.MoreOnAniListClicked,
                SettingsEvent.LogOutClicked,
            ),
            events,
        )
    }

    @Test
    fun theBlurIsOfferedOnlyWhileAdultContentShows() = runComposeUiTest {
        showViewer(DefaultViewer.copy(options = DefaultViewer.options.copy(displayAdultContent = false)))

        onNodeWithText("Show adult content").assertIsOff()
        onNodeWithText("Blur adult covers").assertDoesNotExist()
    }

    /** The blur is a Setting of the device, and the page on AniList needs no login of the app's. */
    @Test
    fun theOptionsAloneAreDisabledUnderTheReasonWhy() = runComposeUiTest {
        val lock = mutableStateOf<OptionsLock?>(null)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                SettingsScreen(
                    SettingsState(
                        guest = false,
                        version = PREVIEW_VERSION,
                        viewer = DefaultViewer.copy(lock = lock.value),
                        choices = DefaultChoices,
                    ),
                    onEvent = { events += it },
                )
            }
        }
        val reasons = mapOf(
            OptionsLock.Offline to "Connect to change these.",
            OptionsLock.LoggedOut to "AniList logged you out. Log in to change these.",
        )
        val options = listOf("Romaji", "Native · 森 遥", "Score format", "Show adult content")

        for (current in listOf(null, OptionsLock.Offline, OptionsLock.LoggedOut)) {
            lock.value = current
            waitForIdle()

            for (option in options) {
                onNodeWithText(option).run { if (current == null) assertIsEnabled() else assertIsNotEnabled() }
            }
            onNodeWithText("Blur adult covers").assertIsEnabled()
            onNodeWithText("More settings on AniList").assertIsEnabled()
            for ((reason, line) in reasons) onAllNodesWithText(line).assertCountEquals(if (reason == current) 1 else 0)
        }
        onNodeWithText("Log in").performClick()
        assertEquals(listOf<SettingsEvent>(SettingsEvent.LogInClicked), events)
    }

    @Test
    fun theKeyboardAloneChangesEveryOptionInAccount() = runComposeUiTest {
        showViewer(DefaultViewer)

        onRoot().performKeyInput {
            // Past the back button to the first title language.
            pressKey(Key.Tab)
            pressKey(Key.Tab)
            pressKey(Key.Enter)
            // The third name order.
            repeat(5) { pressKey(Key.Tab) }
            pressKey(Key.Spacebar)
            // The menu of Score formats.
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
        waitForIdle()
        onNode(isPopup()).performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        waitForIdle()
        onRoot().performKeyInput {
            repeat(3) {
                pressKey(Key.Tab)
                pressKey(Key.Enter)
            }
        }

        assertEquals(
            listOf(
                SettingsEvent.OptionPicked(ViewerOption.Titles(TitleLanguage.ROMAJI)),
                SettingsEvent.OptionPicked(ViewerOption.Names(StaffNameLanguage.NATIVE)),
                SettingsEvent.OptionPicked(ViewerOption.Scores(ScoreFormat.POINT_100)),
                SettingsEvent.OptionPicked(ViewerOption.AdultContent(shown = false)),
                SettingsEvent.BlurAdultCoversSwitched(on = false),
                SettingsEvent.MoreOnAniListClicked,
            ),
            events,
        )
    }

    /** Each stored colour, and the swatch that is picked with and without the wallpaper's colours. */
    @Test
    fun wallpaperIsOfferedOnlyWithDynamicColourAndShowsAsVermilionWithoutIt() = runComposeUiTest {
        val accents = listOf("Orange", "Yellow", "Green", "Teal", "Blue", "Purple", "Pink")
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
                    SettingsState(
                        guest = false,
                        version = PREVIEW_VERSION,
                        choices = DefaultChoices.copy(color = shown.value.first),
                    ),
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
            listOf<SettingsEvent>(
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
                    SettingsState(
                        guest = false,
                        version = PREVIEW_VERSION,
                        choices = DefaultChoices.copy(theme = theme.value),
                    ),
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
            // Past the other six accents to the switch, and to the list layouts.
            repeat(7) { pressKey(Key.Tab) }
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
                SettingsEvent.ColorPicked(ColorSetting.Orange),
                SettingsEvent.PureBlackSwitched(on = true),
                SettingsEvent.ListLayoutPicked(ListLayout.Compact),
                SettingsEvent.VoiceActorLanguagePicked(VoiceActorLanguage.ENGLISH),
            ),
            events,
        )
    }

    @Test
    fun aboutClosesThePage() = runComposeUiTest {
        show()

        val texts = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
            .map { node -> node.config[SemanticsProperties.Text].joinToString(" | ") { it.text } }
        assertEquals(
            listOf(
                "About",
                "Version | 1.2.0 (1002000)",
                "Source code",
                "Privacy policy",
                "Report a problem",
                "Licences | AniKanso is GPL-3.0-or-later",
                "Data from AniList. AniKanso isn’t affiliated with AniList.",
                "Theme songs from AnimeThemes.moe",
            ),
            texts.takeLast(8),
        )
    }

    @Test
    fun eachRowOfAboutIsReported() = runComposeUiTest {
        show()

        for (row in listOf("Version", "Source code", "Privacy policy", "Report a problem", "Licences")) {
            onNodeWithText(row).performScrollTo().performClick()
        }

        assertEquals(AboutEvents, events)
    }

    @Test
    fun theKeyboardAloneReachesEveryRowOfAbout() = runComposeUiTest {
        show(guest = false, wallpaper = null)

        onRoot().performKeyInput {
            // Past the back button and the 15 choices before About.
            repeat(16) { pressKey(Key.Tab) }
            repeat(AboutEvents.size) {
                pressKey(Key.Tab)
                pressKey(Key.Enter)
            }
        }

        assertEquals(AboutEvents, events)
        onNodeWithText("Licences").assertIsDisplayed()
    }

    private fun ComposeUiTest.showViewer(viewer: ViewerState) = show(
        SettingsState(guest = false, version = PREVIEW_VERSION, viewer = viewer, choices = DefaultChoices),
        wallpaper = null,
    )

    private fun ComposeUiTest.show(guest: Boolean = true, wallpaper: Color? = Wallpaper) =
        show(SettingsState(guest, PREVIEW_VERSION, choices = DefaultChoices), wallpaper)

    private fun ComposeUiTest.show(state: SettingsState, wallpaper: Color?) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            // The app's root, which moves the focus with the arrow keys.
            KeyboardShortcutRoot(actions = emptyMap()) {
                SettingsScreen(state, onEvent = { events += it }, wallpaper = wallpaper)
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

/** What the rows of About report, from the top. */
private val AboutEvents = listOf<SettingsEvent>(
    SettingsEvent.VersionClicked,
    SettingsEvent.AboutLinkClicked(AboutLink.SourceCode),
    SettingsEvent.AboutLinkClicked(AboutLink.PrivacyPolicy),
    SettingsEvent.AboutLinkClicked(AboutLink.ReportProblem),
    SettingsEvent.LicencesClicked,
)

private val Wallpaper = Color.Cyan

/** A swatch: a radio button with a name but no text. */
private val isSwatch = SemanticsMatcher("is a swatch") { node ->
    node.config.getOrNull(SemanticsProperties.Selected) != null &&
        node.config.getOrNull(SemanticsProperties.ContentDescription) != null &&
        node.config.getOrNull(SemanticsProperties.Text) == null
}
