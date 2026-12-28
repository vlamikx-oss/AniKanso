// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Add to Planning" in the whole app. The Offline sample stands in for AniList, and keeps what it is sent. */
@OptIn(ExperimentalTestApi::class)
class AddFromDiscoverTest {

    /** Another device added it after the last Sync. */
    @Test
    fun `a title that AniList has already keeps its entry, and its message takes the place of the Undo`() =
        runSampleUiTest { graph ->
            graph.backgroundWork.start()
            assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
            val theirs = runBlocking { graph.forget(WATCHED, MediaListStatus.CURRENT) }
            fun stored() = graph.stored(theirs.mediaId)
            openDiscover(graph)

            add(graph, WATCHED)
            assertEquals(MediaListStatus.PLANNING, stored()?.status)

            val addedAt = mainClock.currentTime
            assertEquals(FlushOutcome.Done, runBlocking { graph.libraryOutbox.flush() })
            awaitText(graph, "$WATCHED was already in your Library")
            assertTrue(mainClock.currentTime - addedAt < UNDO_SHOWS_FOR, "It waited for the Undo to go.")
            assertTrue(onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty())
            assertEquals(theirs, stored())

            onNodeWithText("Use mine").performClick()
            await(graph) { stored()?.status == MediaListStatus.PLANNING }
            assertEquals(theirs.progress, stored()?.progress)
        }

    @Test
    fun `Undo leaves a planned title that AniList had already, and removes one that it had not`() =
        runSampleUiTest { graph ->
            graph.backgroundWork.start()
            assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
            val theirs = runBlocking { graph.forget(PLANNED, MediaListStatus.PLANNING) }
            openDiscover(graph)

            add(graph, PLANNED)
            runBlocking { graph.libraryOutbox.flush() }
            awaitText(graph, "$PLANNED was already in your Library")
            assertTrue(onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty())
            assertTrue(onAllNodesWithText("Use mine").fetchSemanticsNodes().isEmpty())
            // As a click just before the message went.
            runBlocking { graph.libraryEntryActions.undoAdd(theirs.mediaId) }
            runBlocking { graph.libraryOutbox.flush() }
            assertEquals(theirs, graph.stored(theirs.mediaId))

            add(graph, NOBODYS)
            val count = runBlocking { graph.database.libraryDao().statuses().first() }.size
            runBlocking { graph.libraryOutbox.flush() }
            onNodeWithText("Undo").performClick()
            await(graph) { runBlocking { graph.database.libraryDao().statuses().first() }.size == count - 1 }
            runBlocking { graph.libraryOutbox.flush() }
            assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
            assertEquals(count - 1, runBlocking { graph.database.libraryDao().statuses().first() }.size)
        }

    @Test
    fun `A long press opens the sheet, where Enter adds the title with Planning`() = runSampleUiTest { graph ->
        graph.backgroundWork.start()
        assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
        val mediaId = runBlocking { graph.forget(WATCHED, MediaListStatus.CURRENT) }.mediaId
        openDiscover(graph)

        poster(WATCHED).performTouchInput { longClick() }
        awaitText(graph, "Add to your Library")
        waitForIdle()
        onNodeWithText("Planning").assertIsFocused()
        assertEquals(null, graph.stored(mediaId))

        onNodeWithText("Planning").performKeyInput { pressKey(Key.Enter) }
        await(graph) { graph.stored(mediaId)?.status == MediaListStatus.PLANNING }
    }

    private fun ComposeUiTest.openDiscover(graph: SampleGraph) {
        setContent { App(graph) }
        await(graph) { onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("app-discover").performClick()
        await(graph) { onAllNodesWithContentDescription(WATCHED, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Scrolls the first row to [title]. */
    private fun ComposeUiTest.poster(title: String): SemanticsNodeInteraction {
        onAllNodes(
            hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange),
        )
            .onFirst().performScrollToNode(hasContentDescription(title, substring = true))
        return onAllNodesWithContentDescription(title, substring = true).onFirst()
    }

    /** Adds [title] from its menu in the first row. */
    private fun ComposeUiTest.add(graph: SampleGraph, title: String) {
        poster(title).performMouseInput { rightClick() }
        awaitText(graph, "Add to Planning")
        onNodeWithText("Add to Planning").performClick()
        awaitText(graph, "Added $title to Planning")
    }

    private fun SampleGraph.stored(mediaId: Int): LibraryEntryEntity? =
        runBlocking { database.libraryEditWriteDao().entry(mediaId)?.entry }

    /** Deletes the entry of [title], which has this [status], on this device only, and gives it. */
    private suspend fun SampleGraph.forget(title: String, status: MediaListStatus): LibraryEntryEntity {
        val entry = database.libraryDao().entries(MediaType.ANIME, showAdult = true).first()
            .first { title in listOf(it.media.titleRomaji, it.media.titleEnglish) }.entry
        assertEquals(status, entry.status)
        database.useWriterConnection { it.executeSQL("DELETE FROM library_entry WHERE mediaId = ${entry.mediaId}") }
        return entry
    }

    private fun ComposeUiTest.awaitText(graph: SampleGraph, text: String) =
        await(graph) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
}

private const val WATCHED = "The Last Ticket"
private const val PLANNED = "Dust and Stars"
private const val NOBODYS = "The Saturday Genie"

/** In milliseconds: less than a snackbar with a button does. */
private const val UNDO_SHOWS_FOR = 9_000L
