// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.room3.useWriterConnection
import dev.vlamikx.anikanso.core.common.DefaultDispatcherProvider
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

/** How [runSampleTest] ends the graph of a test. */
class SampleGraphTest {

    /** With a plain `close()` a query fails on the closed database, or crashes the test process in SQLite. */
    @Test
    fun `a test may end in the middle of a Sync, wherever that is`() = repeat(30) { round ->
        runSampleTest { graph ->
            graph.backgroundWork.start()
            launch(graph.dispatchers.default) { graph.syncRunner.syncNow() }
            // The Library comes after it, which takes the longest.
            graph.database.viewerDao().viewer().first { it != null }
            launch(graph.dispatchers.default) { graph.libraryRepository.page(MediaType.ANIME, tab = null).collect() }
            // Real time, which `runTest` would skip.
            withContext(DefaultDispatcherProvider.default) { delay(round.milliseconds) }
        }
    }

    @Test
    fun `a database that stays in use fails the test, and is left open`() = runSampleTest { graph ->
        val inUse = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val query = launch(DefaultDispatcherProvider.default) {
            graph.database.useWriterConnection {
                inUse.complete(Unit)
                withContext(NonCancellable) { done.await() }
            }
        }
        inUse.await()

        val failure = assertFailsWith<AssertionError> { graph.stopAndClose(limit = 100.milliseconds) }

        assertContains(failure.message.orEmpty(), "still at work")
        done.complete(Unit)
        query.join()
    }
}
