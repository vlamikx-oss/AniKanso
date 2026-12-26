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
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Add to Planning" in the whole app. The Offline sample stands in for AniList, and keeps what it is sent. */
@OptIn(ExperimentalTestApi::class)
class AddFromDiscoverTest {

    private val folder: Path = createTempDirectory("anikanso-add")

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    /** Another device added it after the last Sync. */
    @Test
    fun `a title that AniList has already keeps its entry, and its message takes the place of the Undo`() =
        runComposeUiTest {
            val graph = sampleGraph()
            graph.backgroundWork.start()
            assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
            val theirs = runBlocking { graph.forget(WATCHED, MediaListStatus.CURRENT) }
            fun stored() = graph.stored(theirs.mediaId)
            openDiscover(graph)

            add(WATCHED)
            assertEquals(MediaListStatus.PLANNING, stored()?.status)

            val addedAt = mainClock.currentTime
            assertEquals(FlushOutcome.Done, runBlocking { graph.libraryOutbox.flush() })
            awaitText("$WATCHED was already in your Library")
            assertTrue(mainClock.currentTime - addedAt < UNDO_SHOWS_FOR, "It waited for the Undo to go.")
            assertTrue(onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty())
            assertEquals(theirs, stored())

            onNodeWithText("Use mine").performClick()
            await { stored()?.status == MediaListStatus.PLANNING }
            assertEquals(theirs.progress, stored()?.progress)
        }

    @Test
    fun `Undo leaves a planned title that AniList had already, and removes one that it had not`() = runComposeUiTest {
        val graph = sampleGraph()
        graph.backgroundWork.start()
        assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
        val theirs = runBlocking { graph.forget(PLANNED, MediaListStatus.PLANNING) }
        openDiscover(graph)

        add(PLANNED)
        runBlocking { graph.libraryOutbox.flush() }
        awaitText("$PLANNED was already in your Library")
        assertTrue(onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty())
        assertTrue(onAllNodesWithText("Use mine").fetchSemanticsNodes().isEmpty())
        // As a click just before the message went.
        runBlocking { graph.libraryEntryActions.undoAdd(theirs.mediaId) }
        runBlocking { graph.libraryOutbox.flush() }
        assertEquals(theirs, graph.stored(theirs.mediaId))

        add(NOBODYS)
        val count = runBlocking { graph.database.libraryDao().statuses().first() }.size
        runBlocking { graph.libraryOutbox.flush() }
        onNodeWithText("Undo").performClick()
        await { runBlocking { graph.database.libraryDao().statuses().first() }.size == count - 1 }
        runBlocking { graph.libraryOutbox.flush() }
        assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
        assertEquals(count - 1, runBlocking { graph.database.libraryDao().statuses().first() }.size)
    }

    @Test
    fun `A long press opens the sheet, where Enter adds the title with Planning`() = runComposeUiTest {
        val graph = sampleGraph()
        graph.backgroundWork.start()
        assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
        val mediaId = runBlocking { graph.forget(WATCHED, MediaListStatus.CURRENT) }.mediaId
        openDiscover(graph)

        poster(WATCHED).performTouchInput { longClick() }
        awaitText("Add to your Library")
        waitForIdle()
        onNodeWithText("Planning").assertIsFocused()
        assertEquals(null, graph.stored(mediaId))

        onNodeWithText("Planning").performKeyInput { pressKey(Key.Enter) }
        await { graph.stored(mediaId)?.status == MediaListStatus.PLANNING }
    }

    private fun ComposeUiTest.openDiscover(graph: SampleGraph) {
        setContent { App(graph) }
        await { onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("app-discover").performClick()
        await { onAllNodesWithContentDescription(WATCHED, substring = true).fetchSemanticsNodes().isNotEmpty() }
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
    private fun ComposeUiTest.add(title: String) {
        poster(title).performMouseInput { rightClick() }
        awaitText("Add to Planning")
        onNodeWithText("Add to Planning").performClick()
        awaitText("Added $title to Planning")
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

    private fun ComposeUiTest.awaitText(text: String) =
        await { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.await(condition: () -> Boolean) = waitUntil(timeoutMillis = 10_000, condition = condition)

    private fun sampleGraph(): SampleGraph = createGraphFactory<SampleGraph.Factory>().create(
        AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
        BuildInfo(
            debug = false,
            offlineSample = true,
            aniListClientId = "1",
            versionName = "0.1.0",
            versionCode = 1000,
        ),
    )
}

private const val WATCHED = "The Last Ticket"
private const val PLANNED = "Dust and Stars"
private const val NOBODYS = "The Saturday Genie"

/** In milliseconds: less than a snackbar with a button does. */
private const val UNDO_SHOWS_FOR = 9_000L
