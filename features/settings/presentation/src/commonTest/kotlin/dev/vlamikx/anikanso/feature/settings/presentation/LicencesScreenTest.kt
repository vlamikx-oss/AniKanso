// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The licences list. On the JVM these tests run with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class LicencesScreenTest {

    private val events = mutableListOf<LicencesEvent>()

    /** The smoke test's flow, `.maestro/smoke.yaml`, waits for a library in this tag, so it is spelled out here. */
    @Test
    fun theListHasTheTagTheSmokeTestLooksIn() = runComposeUiTest {
        show()

        onNodeWithTag("settings-licences-screen").assertIsDisplayed()
        onNodeWithTag("settings-licences-list").performScrollToNode(hasText("Shizuku"))
        onNodeWithText("Shizuku").assertIsDisplayed()
    }

    @Test
    fun aClickOpensTheTextsOfItsLicencesAndCloseReturnsToTheList() = runComposeUiTest {
        show()

        onNodeWithText("Shizuku").performClick()

        onNode(isDialog()).assertIsDisplayed()
        onNode(hasText("Apache License 2.0") and hasAnyAncestor(isDialog())).assertExists()
        onNode(hasText("BSD 3-Clause License") and hasAnyAncestor(isDialog())).assertExists()

        onNodeWithText("Close").performClick()
        onNode(isDialog()).assertDoesNotExist()
        onNodeWithTag("settings-licences-list").assertIsDisplayed()
    }

    @Test
    fun theTextKeepsWhatStandsInAngleBrackets() = runComposeUiTest {
        show()

        onNodeWithText("AniKanso").performClick()

        onNodeWithText("<https://example.org/>", substring = true).assertExists()
    }

    @Test
    fun theKeyboardAloneOpensReadsAndClosesALicence() = runComposeUiTest {
        val long = (1..200).joinToString(separator = "\n\n") { "Paragraph $it" }
        show(LicencesState(persistentListOf(appEntry(version = "1.2.0", licenceText = long))))

        onRoot().performKeyInput {
            // Past the back button.
            repeat(2) { pressKey(Key.Tab) }
            pressKey(Key.Enter)
        }
        onNodeWithText("Paragraph 1").assertIsDisplayed()

        onNode(isDialog()).performKeyInput { repeat(3) { pressKey(Key.PageDown) } }
        waitForIdle()
        onNodeWithText("Paragraph 1").assertIsNotDisplayed()

        onNode(isDialog()).performKeyInput {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
        waitForIdle()
        onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun theBackButtonIsReported() = runComposeUiTest {
        show()

        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<LicencesEvent>(LicencesEvent.BackClicked), events)
    }

    @Test
    fun aParagraphLosesOnlyItsLineBreaks() {
        assertEquals(
            listOf(
                "GNU GENERAL PUBLIC LICENSE Version 3",
                "Copyright (C) 2007 <https://fsf.org/> Everyone may",
                "a) b",
            ),
            paragraphsOf(
                """
                   GNU GENERAL PUBLIC LICENSE
                     Version 3

                Copyright (C) 2007 <https://fsf.org/>
                Everyone may
                

                  a) b
                """,
            ),
        )
        assertEquals(emptyList(), paragraphsOf(""))
        assertEquals(listOf("a", "b"), paragraphsOf(listOf("a", " ", "", "b").joinToString("\n")))
    }

    private fun ComposeUiTest.show(state: LicencesState = LicencesState(PreviewLibraries)) = setContent {
        // Opens and closes a licence as the ViewModel does.
        var shown by remember { mutableStateOf(state) }
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            LicencesScreen(shown, onEvent = { event ->
                events += event
                when (event) {
                    is LicencesEvent.LibraryClicked ->
                        shown = shown.copy(open = state.libraries.single { it.uniqueId == event.id })

                    LicencesEvent.LicenceClosed -> shown = shown.copy(open = null)

                    LicencesEvent.BackClicked -> Unit
                }
            })
        }
    }
}
