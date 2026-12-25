// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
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

    /** Another device added it after the last Sync. An Undo that still shows then would delete that entry. */
    @Test
    fun `a title that AniList has already keeps its entry, and its message takes the place of the Undo`() =
        runComposeUiTest {
            val graph = sampleGraph()
            graph.backgroundWork.start()
            assertEquals(SyncOutcome.Done, runBlocking { graph.syncRunner.syncNow() })
            val theirs = runBlocking { graph.forget(TITLE) }
            fun stored() = runBlocking { graph.database.libraryEditWriteDao().entry(theirs.mediaId)?.entry }
            setContent { App(graph) }
            await { onAllNodesWithTag("home-screen").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("app-discover").performClick()
            await { onAllNodesWithContentDescription(TITLE, substring = true).fetchSemanticsNodes().isNotEmpty() }

            onAllNodesWithContentDescription(TITLE, substring = true).onFirst().performMouseInput { rightClick() }
            awaitText("Add to Planning")
            onNodeWithText("Add to Planning").performClick()
            awaitText("Added $TITLE to Planning")
            assertEquals(MediaListStatus.PLANNING, stored()?.status)

            val addedAt = mainClock.currentTime
            assertEquals(FlushOutcome.Done, runBlocking { graph.libraryOutbox.flush() })
            awaitText("$TITLE was already in your Library")
            assertTrue(mainClock.currentTime - addedAt < UNDO_SHOWS_FOR, "It waited for the Undo to go.")
            assertTrue(onAllNodesWithText("Undo").fetchSemanticsNodes().isEmpty())
            assertEquals(theirs, stored())

            onNodeWithText("Use mine").performClick()
            await { stored()?.status == MediaListStatus.PLANNING }
            assertEquals(theirs.progress, stored()?.progress)
        }

    /** Deletes the entry of [title] on this device only, and gives it. */
    private suspend fun SampleGraph.forget(title: String): LibraryEntryEntity {
        val entry = database.libraryDao().entries(MediaType.ANIME, showAdult = true).first()
            .first { title in listOf(it.media.titleRomaji, it.media.titleEnglish) }.entry
        assertEquals(MediaListStatus.CURRENT, entry.status)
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

private const val TITLE = "The Last Ticket"

/** In milliseconds: less than a snackbar with a button does. */
private const val UNDO_SHOWS_FOR = 9_000L
