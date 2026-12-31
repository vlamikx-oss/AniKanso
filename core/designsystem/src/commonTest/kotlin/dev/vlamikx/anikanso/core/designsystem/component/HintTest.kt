// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The one text of a hint, as a tooltip and to a screen reader, alone and in a row with its own context menu. */
@OptIn(ExperimentalTestApi::class)
class HintTest {

    @Test
    fun aScreenReaderHearsTheHintInPlaceOfTheValue() = runComposeUiTest {
        setContent { Themed { EpisodeValue() } }

        assertEquals(listOf("$EPISODE | "), spokenNodes())
    }

    @Test
    fun hoveringAValueShowsItsHint() = runComposeUiTest {
        setContent { Themed { EpisodeValue() } }

        onNodeWithContentDescription(EPISODE).performMouseInput { moveTo(center) }

        waitUntilExactlyOneExists(hasText(EPISODE))
    }

    @Test
    fun aStatTileIsReadAsItsHint() = runComposeUiTest {
        setContent { Themed { StatTile(AppIcons.AverageScore, value = "85%", hint = "Average score: 85%") } }

        assertEquals(listOf("Average score: 85% | "), spokenNodes())
    }

    @Test
    fun aControlKeepsItsRoleAndClickUnderItsHint() = runComposeUiTest {
        var clicks = 0
        setContent { Themed { InboxButton(onClick = { clicks++ }) } }

        assertEquals(listOf("$INBOX | "), spokenNodes())
        onNodeWithContentDescription(INBOX).assert(hasRole(Role.Button)).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun aButtonWithATerseTextIsReadAsItsHintOnly() = runComposeUiTest {
        setContent {
            Themed {
                ControlHint("Watched episode 10") { label ->
                    FilledTonalButton(onClick = {}, modifier = label) { Text("+1", Modifier.clearAndSetSemantics {}) }
                }
            }
        }

        assertEquals(listOf("Watched episode 10 | "), spokenNodes())
    }

    @Test
    fun aToggleIsOneNodeThatSaysWhetherItIsOn() = runComposeUiTest {
        setContent {
            Themed {
                var checked by remember { mutableStateOf(false) }
                IconToggle(AppIcons.Favourite, checked, onCheckedChange = { checked = it }, hint = "Favourite")
            }
        }

        assertEquals(listOf("Favourite | "), spokenNodes())
        onNodeWithContentDescription("Favourite").assertIsOff().performClick().assertIsOn()
    }

    @Test
    fun aPillSaysItsValueInItsHintAndWhetherItIsOn() = runComposeUiTest {
        setContent {
            Themed {
                var checked by remember { mutableStateOf(false) }
                PillToggle(AppIcons.Favourite, "23k", checked, onCheckedChange = {
                    checked = it
                }, hint = "Favourite, 23k")
            }
        }

        assertEquals(listOf("Favourite, 23k | "), spokenNodes())
        onNodeWithContentDescription("Favourite, 23k").assertIsOff().performClick().assertIsOn()
    }

    @Test
    fun aLongPressOnAValueInARowShowsItsHintAndNotTheMenu() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithHints(onPick = { picked += it }) }

        longPress(EPISODE)

        assertEquals(listOf(true, false), listOf(isShown(EPISODE), isShown(MENU_ITEM)))
        assertEquals(emptyList(), picked)
    }

    @Test
    fun aLongPressOnAnIconButtonInARowShowsItsHintAndNotTheMenu() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithHints(onPick = { picked += it }) }

        longPress(INBOX)

        assertEquals(listOf(true, false), listOf(isShown(INBOX), isShown(MENU_ITEM)))
        assertEquals(emptyList(), picked)
    }

    @Test
    fun aLongPressOnADisabledButtonInARowShowsItsHintAndNotTheMenu() = runComposeUiTest {
        setContent { RowWithHints(onPick = {}, buttonEnabled = false) }

        longPress(INBOX)

        assertEquals(listOf(true, false), listOf(isShown(INBOX), isShown(MENU_ITEM)))
    }

    @Test
    fun aLongPressElsewhereOnTheRowOpensTheMenuEvenAfterOneOnAHint() = runComposeUiTest {
        setContent { RowWithHints(onPick = {}) }

        longPress(EPISODE)
        longPress(onNodeWithText(TITLE, useUnmergedTree = true))

        assertTrue(isShown(MENU_ITEM))
    }

    @Test
    fun aLongPressOnTheTitleRightAboveAHintOpensTheMenu() = runComposeUiTest {
        setContent {
            Themed {
                ClickableSurface(onClick = {}, contextMenu = persistentListOf(ContextMenuItem(MENU_ITEM) {})) {
                    Column {
                        Text(TITLE)
                        EpisodeValue()
                    }
                }
            }
        }

        longPress(onNodeWithText(TITLE, useUnmergedTree = true))

        assertEquals(listOf(false, true), listOf(isShown(EPISODE), isShown(MENU_ITEM)))
    }

    @Test
    fun aTapOnAValueInARowClicksTheRow() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithHints(onPick = { picked += it }) }

        touchOn(EPISODE) { click() }

        assertEquals(listOf("the row"), picked)
    }

    @Test
    fun aScreenReaderGetsTheHintsOfARowAndItsMenu() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithHints(onPick = { picked += it }) }

        val row = onNodeWithText(TITLE).assertContentDescriptionEquals(EPISODE).fetchSemanticsNode()
        assertTrue(row.config[SemanticsActions.CustomActions].single { it.label == MENU_ITEM }.action())
        onNodeWithContentDescription(INBOX).performClick()

        assertEquals(listOf(MENU_ITEM, "the button"), picked)
    }
}

private const val TITLE = "Frieren"
private const val EPISODE = "Episode 9 of 12"
private const val INBOX = "Inbox · 3 new"
private const val MENU_ITEM = "Edit entry"

@Composable
@NonRestartableComposable
private fun Themed(content: @Composable () -> Unit) {
    AniKansoTheme(colorSource = ColorSource.Vermilion, content = content)
}

@Composable
@NonRestartableComposable
private fun EpisodeValue() {
    IconValue(AppIcons.Episodes, value = "9 / 12", hint = EPISODE)
}

@Composable
private fun InboxButton(onClick: () -> Unit, enabled: Boolean = true) {
    ControlHint(INBOX) { label ->
        IconButton(onClick = onClick, modifier = label, enabled = enabled) {
            Icon(AppIcons.Inbox.painter(), contentDescription = null)
        }
    }
}

/** A row with a context menu, a title, a hinted value and an icon button. [onPick] gets what is clicked. */
@Composable
private fun RowWithHints(onPick: (String) -> Unit, buttonEnabled: Boolean = true) {
    Themed {
        ClickableSurface(
            onClick = { onPick("the row") },
            contextMenu = persistentListOf(ContextMenuItem(MENU_ITEM) { onPick(MENU_ITEM) }),
        ) {
            Row {
                Text(TITLE)
                EpisodeValue()
                InboxButton(onClick = { onPick("the button") }, enabled = buttonEnabled)
            }
        }
    }
}

/** Touches the hinted element that [hint] names, wherever its semantics are merged into. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.touchOn(hint: String, touch: TouchInjectionScope.() -> Unit) {
    onNodeWithContentDescription(hint, useUnmergedTree = true).performTouchInput(touch)
}

/**
 * Long-presses the hinted element that [hint] names. A tooltip hides after a second and a half of the test's clock, which
 * runs on by itself while the test waits for a slow machine, so from here on only the test moves the clock.
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.longPress(hint: String) =
    longPress(onNodeWithContentDescription(hint, useUnmergedTree = true))

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.longPress(node: SemanticsNodeInteraction) {
    waitForIdle()
    mainClock.autoAdvance = false
    node.performTouchInput { longClick() }
    mainClock.advanceTimeBy(POPUP_OPENS_MILLIS)
}

/** Long enough for a tooltip or a menu to open, and too short for a tooltip to hide. */
private const val POPUP_OPENS_MILLIS = 300L

/** Whether [text] is on the screen as a text, as a tooltip or a menu item is, rather than only as a label. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.isShown(text: String): Boolean =
    onAllNodes(hasText(text)).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()

private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

/** Every node a screen reader would stop at, as "its label | its text". An unnamed one with an action counts too. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.spokenNodes(): List<String> {
    val hasSomething = SemanticsMatcher("has a label, a text or an action") { node ->
        node.label.isNotEmpty() || node.text.isNotEmpty() || SemanticsActions.OnClick in node.config ||
            SemanticsActions.OnLongClick in node.config
    }
    return onAllNodes(hasSomething).fetchSemanticsNodes().map { "${it.label} | ${it.text}" }
}

private val SemanticsNode.label: String
    get() = config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty().joinToString()

private val SemanticsNode.text: String
    get() = config.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().joinToString()
