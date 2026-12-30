// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import kotlin.concurrent.Volatile

/**
 * Opens one connection with [real], and gives out the same one again until it is closed. For one database in memory,
 * which exists only as long as its connection.
 *
 * Room 3.0.3 drops the connection it has just opened when the query that needed it was cancelled meanwhile. It still
 * takes the database for set up, so on a new connection it wouldn't create the tables. Room uses one connection at a
 * time for a database in memory, so when it asks for another, it has dropped or closed the first.
 *
 * Room 3.1.0-rc01 also closes the connection it drops, so this has nothing left to give out. An update to 3.1 needs
 * another way, and `DatabaseBindingsTest` fails until it has one.
 */
internal class KeptConnectionDriver(private val real: SQLiteDriver) : SQLiteDriver {
    private var kept: KeptConnection? = null

    /** Room calls this under a lock. */
    override fun open(fileName: String): SQLiteConnection =
        kept?.takeUnless { it.isClosed } ?: KeptConnection(real.open(fileName)).also { kept = it }
}

private class KeptConnection(private val real: SQLiteConnection) : SQLiteConnection by real {
    @Volatile
    var isClosed = false
        private set

    override fun close() {
        isClosed = true
        real.close()
    }
}
