// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.test.assertTrue

/** The bundled SQLite, which calls [onFirstOpen] while Room opens its first connection. */
internal class OpeningDriver : SQLiteDriver {
    private val real = BundledSQLiteDriver()
    private val opened = mutableListOf<SQLiteConnection>()

    var onFirstOpen: () -> Unit = {}

    override fun open(fileName: String): SQLiteConnection {
        if (opened.isEmpty()) onFirstOpen()
        return real.open(fileName).also(opened::add)
    }

    /** Also closes a connection that Room dropped, which would keep the file from being deleted on Windows. */
    fun closeAll() = opened.forEach { it.close() }
}

/** Runs the first query of [database], which has this driver, and cancels it while Room opens the database for it. */
internal suspend fun OpeningDriver.cancelTheFirstQuery(database: AppDatabase) = coroutineScope {
    val query = launch(start = CoroutineStart.LAZY) { database.remoteKeyDao().remoteKey("items") }
    onFirstOpen = { query.cancel() }
    query.join()
    assertTrue(query.isCancelled, "The query didn't open the database.")
}
