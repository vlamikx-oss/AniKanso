// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The Viewer whose data is on this device, which outlives their token. */
internal fun interface StoredViewer {

    /** The Viewer's id, or null when nobody's data is here. */
    suspend fun id(): Int?
}

/** Takes the id from the `viewer` row. A database that can't be read counts as one without a Viewer. */
@ContributesBinding(AppScope::class)
@Inject
internal class DatabaseViewer(private val database: AppDatabase) : StoredViewer {

    override suspend fun id(): Int? = runSuspendCatching { database.viewerDao().id() }
        .onFailure { log.w(it) { "The stored Viewer can't be read" } }
        .getOrNull()
}

private val log = Logger.withTag("StoredViewer")
