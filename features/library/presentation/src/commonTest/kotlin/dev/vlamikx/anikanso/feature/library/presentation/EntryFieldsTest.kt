// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.MAX_NOTES_LENGTH
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The counts, the dates and the notes of the edit sheet. A count shows at once, as it does in the app. */
@OptIn(ExperimentalTestApi::class)
class EntryFieldsTest {

    private val anime = libraryRow(id = 1, MediaListStatus.CURRENT).media
    private val watching = TrackedEntry.New.copy(status = MediaListStatus.CURRENT, progress = 3)
    private var media by mutableStateOf(anime)
    private var entry by mutableStateOf(watching)
    private var notes by mutableStateOf<String?>("")
    private val changes = mutableListOf<EntryChange>()
    private val typed = mutableListOf<String>()
    private val left = mutableListOf<String>()

    @Test
    fun theStepsStopAtNothingAndAtTheKnownTotal() = runComposeUiTest {
        entry = watching.copy(progress = 11)
        show()
        onNodeWithContentDescription("Episode 11 of 12").assertIsDisplayed()
        onNodeWithContentDescription("Rewatched 0 times").assertIsDisplayed()
        onNodeWithContentDescription("Rewatches: −1").assertIsNotEnabled()

        onNodeWithContentDescription("Episodes watched: +1").performClick()
        onNodeWithContentDescription("Episodes watched: +1").assertIsNotEnabled()
        onNodeWithContentDescription("Episodes watched: −1").assertIsEnabled().performClick()
        onNodeWithContentDescription("Rewatches: +1").performClick()

        assertEquals(
            listOf(EntryChange.Progress(12), EntryChange.Progress(11), EntryChange.Rewatches(1)),
            changes.toList(),
        )
    }

    @Test
    fun aTypedCountIsKeptOnDoneOrOnceTheFocusLeavesAndNeverAboveTheTotal() = runComposeUiTest {
        show()
        field("Episodes watched").requestFocus()
        waitForIdle()
        field("Episodes watched").performTextInput("7")
        assertEquals(emptyList(), changes.toList())
        field("Episodes watched").performImeAction()
        waitForIdle()
        assertEquals(listOf<EntryChange>(EntryChange.Progress(7)), changes.toList())

        field("Episodes watched").performTextInput("99")
        field("Rewatches").requestFocus()
        waitForIdle()
        assertEquals(EntryChange.Progress(12), changes.last())
        field("Episodes watched").assertTextEquals("12")

        // Left as it is, or empty, it changes nothing.
        field("Episodes watched").performTextReplacement("")
        field("Rewatches").requestFocus()
        waitForIdle()
        field("Episodes watched").assertTextEquals("12")
        assertEquals(2, changes.size)
    }

    @Test
    fun moreThanTheTotalStaysUntilAnotherNumberIsTyped() = runComposeUiTest {
        entry = watching.copy(progress = 13)
        show()
        field("Episodes watched").requestFocus()
        field("Rewatches").requestFocus()
        waitForIdle()
        assertEquals(emptyList(), changes.toList())
        onNodeWithContentDescription("Episodes watched: +1").assertIsNotEnabled()

        onNodeWithContentDescription("Episodes watched: −1").performClick()
        assertEquals(listOf<EntryChange>(EntryChange.Progress(12)), changes.toList())
    }

    @Test
    fun withNoKnownTotalThereIsNoEnd() = runComposeUiTest {
        media = anime.copy(episodes = null)
        entry = watching.copy(progress = 999)
        show()
        onNodeWithContentDescription("Episode 999").assertIsDisplayed()

        onNodeWithContentDescription("Episodes watched: +1").performClick()

        assertEquals(listOf<EntryChange>(EntryChange.Progress(1_000)), changes.toList())
        field("Episodes watched").assertTextEquals("1000")
    }

    @Test
    fun aMangaCountsChaptersVolumesAndRereads() = runComposeUiTest {
        media = anime.copy(type = MediaType.MANGA, episodes = null, chapters = 40, volumes = 5)
        entry = watching.copy(progressVolumes = 1, rewatches = 1)
        show()
        onNodeWithContentDescription("Chapter 3 of 40").assertIsDisplayed()
        onNodeWithContentDescription("Volume 1 of 5").assertIsDisplayed()
        onNodeWithContentDescription("Reread 1 time").assertIsDisplayed()

        onNodeWithContentDescription("Chapters read: +1").performClick()
        onNodeWithContentDescription("Volumes read: +1").performClick()
        onNodeWithContentDescription("Rereads: −1").performClick()

        assertEquals(
            listOf(EntryChange.Progress(4), EntryChange.Volumes(2), EntryChange.Rewatches(0)),
            changes.toList(),
        )
    }

    @Test
    fun aDateIsPickedFromTodayAndAPartialOneFromItsMonth() = runComposeUiTest {
        show()
        onNodeWithContentDescription("Not started").performClick()
        onNodeWithText("OK").performClick()
        waitForIdle()
        assertEquals(EntryChange.Started(PartialDate(2026, 1, 16)), changes.last())
        onNodeWithContentDescription("Started: Jan 16, 2026").assertIsDisplayed()

        entry = watching.copy(completedOn = PartialDate(2019, 3, null))
        waitForIdle()
        // It shows as stored, and no day is picked for the user.
        onNodeWithContentDescription("Completed: Mar 2019").performClick()
        waitForIdle()
        onNodeWithText("March 2019").assertIsDisplayed()
        onNodeWithText("OK").assertIsNotEnabled()
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertEquals(1, changes.size)

        onNodeWithContentDescription("Clear completion date").performClick()
        waitForIdle()
        assertEquals(EntryChange.Completed(null), changes.last())
        onNodeWithContentDescription("Not completed").assertIsDisplayed()
        onNodeWithContentDescription("Clear completion date").assertDoesNotExist()
    }

    @Test
    fun aDateThatNoCalendarHasStillOpensThePicker() = runComposeUiTest {
        val dates = listOf(PartialDate(2019, 2, 31), PartialDate(1, 1, 1), PartialDate(null, null, 5))
        entry = watching.copy(startedOn = dates.first())
        show()
        for (date in dates) {
            entry = watching.copy(startedOn = date)
            waitForIdle()
            onNode(hasContentDescription("Started: ", substring = true)).performClick()
            onNodeWithText("Cancel").performClick()
            waitForIdle()
        }
        assertEquals(emptyList(), changes.toList())
    }

    @Test
    fun notesFromElsewhereShowUnlessSomethingWasTyped() = runComposeUiTest {
        show()
        onNodeWithText("Add notes").assertIsDisplayed()
        notes = "From a Sync"
        waitForIdle()
        field("Notes").assertTextEquals("From a Sync")

        field("Notes").performTextReplacement("Mine ")
        waitForIdle()
        assertEquals("Mine ", typed.last())
        notes = "Another"
        waitForIdle()
        field("Notes").assertTextEquals("Mine ")

        // Stored without the space at its end, which stays while someone types.
        notes = "Mine"
        waitForIdle()
        field("Notes").assertTextEquals("Mine ")
        notes = "From a Sync again"
        waitForIdle()
        field("Notes").assertTextEquals("From a Sync again")

        notes = null
        waitForIdle()
        assertEquals(emptyList(), left)
    }

    @Test
    fun anEarlierTextThatIsStoredLateDoesNotReplaceTheLastOne() = runComposeUiTest {
        notes = "A"
        show()
        field("Notes").performTextReplacement("AB")
        waitForIdle()
        field("Notes").performTextReplacement("A")
        waitForIdle()
        notes = "AB"
        waitForIdle()
        field("Notes").assertTextEquals("A")

        notes = null
        waitForIdle()
        assertEquals(listOf("AB", "A"), typed)
        assertEquals(listOf("A"), left)
    }

    @Test
    fun notesThatWereNotStoredYetGoWithTheSheet() = runComposeUiTest {
        show()
        field("Notes").performTextInput("Mine")
        waitForIdle()
        notes = null
        waitForIdle()

        assertEquals(listOf("Mine"), left)
    }

    @Test
    fun theLengthOfTheNotesShowsNearTheirEndAndStopsThere() = runComposeUiTest {
        notes = "a".repeat(5_499)
        show()
        onNodeWithContentDescription("5,499 of 6,000 characters").assertDoesNotExist()

        field("Notes").performTextInput("b")
        waitForIdle()
        onNodeWithContentDescription("5,500 of 6,000 characters").assertIsDisplayed()

        // What fits of a long text is taken, and half an emoji isn't.
        field("Notes").performTextInput("c".repeat(499) + "\uD83D\uDE00" + "d".repeat(50))
        waitForIdle()
        assertEquals("a".repeat(5_499) + "b" + "c".repeat(499), typed.last())
        field("Notes").performTextInput("e")
        field("Notes").performTextInput("f")
        waitForIdle()
        assertEquals(MAX_NOTES_LENGTH, typed.last().length)
        assertTrue(typed.last().endsWith("ce"))
    }

    @Test
    fun tabLeavesTheNotes() = runComposeUiTest {
        show()
        field("Notes").requestFocus()
        waitForIdle()
        onAllNodes(isRoot())[0].performKeyInput { pressKey(Key.Tab) }
        waitForIdle()

        assertEquals(emptyList(), typed)
        field("Notes").assertIsNotFocused()
    }

    private fun ComposeUiTest.field(name: String) = onNode(hasContentDescription(name) and hasSetTextAction())

    /** As the app's rules store it, apart from what they fill in. */
    private fun store(change: EntryChange) {
        changes += change
        entry = when (change) {
            is EntryChange.Progress -> entry.copy(progress = change.count)
            is EntryChange.Volumes -> entry.copy(progressVolumes = change.count)
            is EntryChange.Rewatches -> entry.copy(rewatches = change.count)
            is EntryChange.Started -> entry.copy(startedOn = change.on)
            is EntryChange.Completed -> entry.copy(completedOn = change.on)
        }
    }

    private fun ComposeUiTest.show() {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                Column(Modifier.requiredWidth(412.dp)) {
                    CountRows(media, entry, ::store)
                    DateRow(entry, today = LocalDate(2026, 1, 16), ::store)
                    notes?.let { NotesRow(it, onType = { text -> typed += text }, onLeave = { text -> left += text }) }
                }
            }
        }
        waitForIdle()
    }
}
