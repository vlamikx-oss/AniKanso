// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Reads the Outbox from the Pending edits in the database. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibraryOutboxImpl(database: AppDatabase) : LibraryOutbox {

    override val pending: Flow<PendingEdits?> = database.libraryDao().pendingEdits()
        .map { waiting -> waiting.oldestEditedAt?.let { PendingEdits(waiting.count, it) } }
        .distinctUntilChanged()
}
