// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.room3.useReaderConnection
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A logout of the Offline sample's Viewer through the app's own dependency graph (ADR-0069), on real Room. */
class SampleLogOutTest {

    @Test
    fun `a logout deletes all that a Sync, an edit and Profile stored, and the next login starts anew`() =
        runSampleTest { graph ->
            graph.backgroundWork.start()
            graph.recordedJob.calls.first { it == listOf("start") }
            graph.syncRunner.syncNow()
            val row = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first()).rows.first()
            graph.libraryEntryActions.incrementProgress(row.media.id)
            graph.profileRepository.stats().filterIsInstance<Cached.Content<*>>().first()
            for (table in ViewersTables) assertTrue(graph.database.rowsIn(table) > 0, "$table has nothing to delete")

            graph.loginRepository.logOut()

            assertEquals(SessionState.Guest, graph.session.state.value)
            assertContains(graph.recordedJob.calls.value, "stop")
            for (table in ViewersTables) assertEquals(0, graph.database.rowsIn(table), table)
            assertNull(graph.libraryOutbox.pending.first())
            assertNull(graph.syncRunner.syncNow(), "a Guest has nothing to sync")

            graph.loginRepository.resume()

            assertEquals(SyncOutcome.Done, graph.syncRunner.syncNow())
            assertNotNull(graph.database.viewerDao().id())
        }

    @Test
    fun `a removal that can still be undone is sent when its Viewer syncs and logs out`() = runSampleTest { graph ->
        graph.syncRunner.syncNow()
        val row = assertNotNull(graph.libraryRepository.page(MediaType.ANIME, tab = null).first()).rows.first()
        graph.libraryEntryActions.remove(row.media.id, undoable = true)
        assertNull(graph.libraryOutbox.pending.first())

        graph.libraryOutbox.settleRemovals()
        assertEquals(1, graph.libraryOutbox.pending.first()?.count)
        assertEquals(FlushOutcome.Done, graph.libraryOutbox.flush(someoneWaits = true))
        graph.loginRepository.logOut()
        graph.loginRepository.resume()
        graph.syncRunner.syncNow()

        assertNull(graph.database.libraryEditWriteDao().entry(row.media.id))
    }

    @Test
    fun `a logout during a Sync leaves nothing behind`() = runSampleTest { graph ->
        val sync = async { graph.syncRunner.syncNow() }
        // The Library comes after it, which takes the longest.
        graph.database.viewerDao().viewer().first { it != null }

        graph.loginRepository.logOut()

        sync.await()
        for (table in ViewersTables) assertEquals(0, graph.database.rowsIn(table), table)
    }
}

/** Every table that a logout empties, but the paged lists: nothing here opens one. */
private val ViewersTables = listOf(
    "viewer",
    "library_entry",
    "library_media",
    "library_media_genre",
    "custom_list_membership",
    "library_sync",
    "pending_edit",
    // Only the Viewer's Stats are in it.
    "snapshot",
)

private suspend fun AppDatabase.rowsIn(table: String): Int = useReaderConnection { connection ->
    connection.usePrepared("SELECT COUNT(*) FROM `$table`") { statement ->
        statement.step()
        statement.getLong(0).toInt()
    }
}
