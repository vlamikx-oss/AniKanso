// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.vlamikx.anikanso.core.designsystem.component.ModalSheet
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalOnline
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** The edit sheet, in the app's own sheet. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class EditEntryScreenTest {

    private val events = mutableListOf<EditEntryEvent>()
    private var closed by mutableIntStateOf(0)
    private val escape = DirectNavigationEventInput()

    private val someDay = PartialDate(2019, 3, null)
    private val watching = EditEntryState.Title(
        media = libraryRow(id = 1, MediaListStatus.CURRENT).media,
        titleLanguage = TitleLanguage.ROMAJI,
        entry = TrackedEntry.New.copy(status = MediaListStatus.CURRENT, progress = 3, startedOn = someDay),
        score = ScoreState(ScoreFormat.POINT_100, shown = 73.0),
        notes = "",
        listing = ListingState(
            persistentListOf(CustomListChoice("Rainy evenings", isIn = true), CustomListChoice("2019", isIn = false)),
        ),
        today = LocalDate(2026, 1, 16),
    )

    @Test
    fun theKeyboardAloneEditsEveryFieldRemovesAndCloses() = runComposeUiTest {
        show(watching)
        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("TV\u00A0· 12 episodes").assertIsDisplayed()
        onNodeWithContentDescription("Watching").assertIsSelected()
        onNodeWithContentDescription("Completed").assertIsNotSelected()

        // In this order, so that each is ahead of the one before it.
        tabTo("Completed")
        press(listOf(Key.Enter))
        tabTo("Episodes watched")
        type("7")
        press(listOf(Key.Enter))
        tabTo("Episodes watched: +1")
        press(listOf(Key.Enter))
        tabTo("Rewatches")
        type("2")
        tabTo("Rewatches: +1")
        tabTo("Score", hasSetTextAction().not())
        press(listOf(Key.DirectionRight))
        tabTo("Clear start date")
        press(listOf(Key.Enter))
        tabTo("Not completed")
        press(listOf(Key.Enter))
        onNodeWithText("Cancel").assertIsDisplayed()
        tabTo("OK")
        press(listOf(Key.Enter))
        tabTo("Notes")
        type("go")
        tabTo("Rainy evenings")
        press(listOf(Key.Spacebar))
        tabTo("2019")
        press(listOf(Key.Enter))
        tabTo("Hide from status lists")
        press(listOf(Key.Enter))
        tabTo("Private: only you can see this entry")
        press(listOf(Key.Enter))
        tabTo("Remove")
        press(listOf(Key.Enter))
        assertEquals(
            listOf(
                EditEntryEvent.StatusPicked(MediaListStatus.COMPLETED),
                EditEntryEvent.EntryChanged(EntryChange.Progress(7)),
                EditEntryEvent.EntryChanged(EntryChange.Progress(8)),
                EditEntryEvent.EntryChanged(EntryChange.Rewatches(2)),
                EditEntryEvent.ScorePicked(74.0),
                EditEntryEvent.EntryChanged(EntryChange.Started(null)),
                EditEntryEvent.EntryChanged(EntryChange.Completed(PartialDate(2026, 1, 16))),
                EditEntryEvent.NotesTyped("go"),
                EditEntryEvent.ListingChanged(ListingChange.CustomList("Rainy evenings", isIn = false)),
                EditEntryEvent.ListingChanged(ListingChange.CustomList("2019", isIn = true)),
                EditEntryEvent.ListingChanged(ListingChange.Hidden(true)),
                EditEntryEvent.ListingChanged(ListingChange.Private(true)),
                EditEntryEvent.RemoveClicked,
            ),
            events,
        )

        pressEscape()
        waitForIdle()
        assertEquals(1, closed)
        assertEquals(EditEntryEvent.NotesLeft("go"), events.last())
    }

    @Test
    fun aTapStoresTheNumberThatIsStillBeingTypedFirst() = runComposeUiTest {
        show(watching)
        val progress = onNode(hasContentDescription("Episodes watched") and hasSetTextAction())
        progress.requestFocus()
        progress.performTextInput("5")
        onNodeWithContentDescription("Completed").performTouchInput { click() }
        waitForIdle()
        progress.requestFocus()
        progress.performTextInput("6")
        onNodeWithText("Remove").performTouchInput { click() }
        waitForIdle()

        assertEquals(
            listOf(
                EditEntryEvent.EntryChanged(EntryChange.Progress(5)),
                EditEntryEvent.StatusPicked(MediaListStatus.COMPLETED),
                EditEntryEvent.EntryChanged(EntryChange.Progress(6)),
                EditEntryEvent.RemoveClicked,
            ),
            events,
        )
    }

    @Test
    fun whatHideAndPrivateMeanShowsWhileTheyAreOn() = runComposeUiTest {
        val lists = persistentListOf(CustomListChoice("Rainy evenings", isIn = true))
        var listing by mutableStateOf(ListingState(lists))
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                ListingRows(listing, onChange = {}, onRemove = {})
            }
        }
        onNodeWithText("Rainy evenings").assertIsSelected()
        onNodeWithText("Only you can see this entry").assertDoesNotExist()

        // Its Custom list shows it too.
        listing = ListingState(lists, hidden = true, private = true)
        waitForIdle()
        onNodeWithContentDescription("Hide from status lists").assertIsSelected()
        onNodeWithText("Shows only in search").assertDoesNotExist()
        onNodeWithText("Only you can see this entry").assertIsDisplayed()

        listing = ListingState(persistentListOf(CustomListChoice("Rainy evenings", isIn = false)), hidden = true)
        waitForIdle()
        onNodeWithText("Shows only in search").assertIsDisplayed()
        onNodeWithText("Only you can see this entry").assertDoesNotExist()

        listing = ListingState()
        waitForIdle()
        onNodeWithContentDescription("Hide from status lists").assertDoesNotExist()
        onNodeWithContentDescription("Custom lists").assertDoesNotExist()
        onNodeWithContentDescription("Private: only you can see this entry").assertIsNotSelected()
    }

    @Test
    fun aTitleOutsideTheLibraryOffersTheStatusesOfItsType() = runComposeUiTest {
        show(
            watching.copy(
                media = watching.media.copy(type = MediaType.MANGA),
                entry = null,
                score = null,
                listing = null,
            ),
        )
        onNodeWithText("Add to your Library").assertIsDisplayed()
        onNodeWithText("Remove").assertDoesNotExist()
        for (word in listOf("Reading", "Rereading", "Planning", "Completed", "Paused", "Dropped")) {
            onNodeWithText(word).assertIsDisplayed()
        }
    }

    @Test
    fun noStatusIsPickedOutForATitleOutsideTheLibrary() = runComposeUiTest {
        show(watching.copy(entry = null))
        for (word in listOf("Watching", "Rewatching", "Planning", "Completed", "Paused", "Dropped")) {
            onNodeWithText(word)
                .assertIsNotFocused()
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        }

        press(listOf(Key.Enter))
        assertEquals(emptyList(), events)
        assertEquals(0, closed)

        tabTo("Watching")
        press(listOf(Key.Enter))
        assertEquals(listOf<EditEntryEvent>(EditEntryEvent.AddPicked(MediaListStatus.CURRENT)), events)
    }

    @Test
    fun aFailureSaysWhyAndCanBeTriedAgain() = runComposeUiTest {
        show(EditEntryState.Failed(LoadFailure.Offline))
        onNodeWithText("Couldn’t load this title").assertIsDisplayed()
        onNodeWithText("You’re offline").assertIsDisplayed()
        onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun theNetworksReturnTriesAgain() = runComposeUiTest {
        val online = MutableStateFlow(false)
        val sent = mutableListOf<EditEntryEvent>()
        setContent {
            CompositionLocalProvider(LocalOnline provides online) {
                AniKansoTheme(colorSource = ColorSource.Vermilion) {
                    EditEntryScreen(EditEntryState.Failed(LoadFailure.Offline), onEvent = { sent += it })
                }
            }
        }
        waitForIdle()

        online.value = true
        waitForIdle()

        assertEquals(listOf<EditEntryEvent>(EditEntryEvent.RetryClicked), sent)
    }

    @Test
    fun aGuestIsAskedToLogIn() = runComposeUiTest {
        show(EditEntryState.Guest)
        onNodeWithText("Track this title").assertIsDisplayed()
        onNodeWithText("Log in to keep it in your Library and sync it with AniList.").assertIsDisplayed()
    }

    @Test
    fun aHiddenAdultTitleSaysWhereToTurnThemOn() = runComposeUiTest {
        show(EditEntryState.AdultHidden)
        onNodeWithText("Adult content is hidden").assertIsDisplayed()
        onNodeWithText("Turn it on in Settings").assertIsDisplayed()
        onNodeWithText("Title 1").assertDoesNotExist()
    }

    @Test
    fun allStatusesStayOnOneLineInANarrowWindowAndWithLargeText() = runComposeUiTest {
        var width by mutableStateOf(384.dp)
        var fontScale by mutableFloatStateOf(1f)
        var status by mutableStateOf(MediaListStatus.CURRENT)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                AniKansoTheme(colorSource = ColorSource.Vermilion) {
                    Box(Modifier.requiredWidth(width)) {
                        EditEntryScreen(watching.copy(entry = watching.entry?.copy(status = status)), onEvent = {})
                    }
                }
            }
        }
        for (case in listOf(384.dp to 1f, 360.dp to 1f, 384.dp to 1.3f, 411.dp to 2f, 320.dp to 2f)) {
            for (picked in MediaListStatus.entries) {
                width = case.first
                fontScale = case.second
                status = picked
                waitForIdle()
                val options = onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                    .fetchSemanticsNodes().map { it.boundsInRoot }
                assertEquals(6, options.size)
                assertEquals(1, options.map { it.center.y }.distinct().size, "$picked in $case: $options")
            }
        }
    }

    /** A window of the desktop app turns the key into this. The test's scene has no window. */
    private fun ComposeUiTest.pressEscape() = runOnIdle { escape.backCompleted() }

    /** The sheet's own window. A tooltip that shows is one too. */
    private fun ComposeUiTest.sheetRoot() = onNode(isRoot() and hasAnyDescendant(hasTestTag(TestTags.EDIT_ENTRY)))

    /** A key press types nothing in a test. */
    private fun ComposeUiTest.type(text: String) {
        onNode(isFocused() and hasSetTextAction()).performTextInput(text)
        waitForIdle()
    }

    /** Goes on with Tab to the control that is called [name], and fails when that is not ahead. */
    private fun ComposeUiTest.tabTo(name: String, matcher: SemanticsMatcher = isFocused()) {
        val focused = isFocused() and matcher and
            (hasContentDescription(name) or hasText(name) or hasAnyDescendant(hasText(name)))
        repeat(MOST_TABS) {
            press(listOf(Key.Tab))
            if (onAllNodes(focused).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Tab doesn't get to $name.")
    }

    private fun ComposeUiTest.press(keys: List<Key>) = keys.forEach { key ->
        sheetRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: EditEntryState) {
        setContent {
            val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            DisposableEffect(dispatcher) {
                dispatcher?.addInput(escape)
                onDispose { dispatcher?.removeInput(escape) }
            }
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                if (closed == 0) {
                    ModalSheet(onDismiss = { closed++ }) { EditEntryScreen(state, onEvent = { events += it }) }
                }
            }
        }
        waitForIdle()
        onNodeWithTag(TestTags.EDIT_ENTRY).assertIsDisplayed()
    }
}

private const val MOST_TABS = 60
