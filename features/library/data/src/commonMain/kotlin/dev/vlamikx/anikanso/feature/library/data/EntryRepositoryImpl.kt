// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryRepository
import dev.vlamikx.anikanso.feature.library.domain.EntryRules
import dev.vlamikx.anikanso.feature.library.domain.StatusPick
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlin.time.Clock

/** Reads one title from the tables, and edits its entry there. */
@ContributesBinding(AppScope::class)
@Inject
internal class EntryRepositoryImpl(
    private val database: AppDatabase,
    private val remote: LibraryRemoteDataSource,
    private val edits: RuledEdits,
    private val dispatchers: DispatcherProvider,
    clock: Clock,
    timeZone: TimeZoneProvider,
) : EntryRepository {

    private val rules = EntryRules(clock, timeZone)

    /** It reads an adult title even while those are off, to say that it is hidden rather than missing. */
    override fun title(mediaId: Int): Flow<EditableTitle?> = combine(
        database.catalogueDao().media(mediaId, showAdult = true),
        database.libraryDao().entriesOf(listOf(mediaId), showAdult = true),
        database.viewerDao().optionValues(),
    ) { media, entries, options ->
        media?.let {
            EditableTitle(
                media = it.toCard(),
                entry = entries.singleOrNull()?.entry?.toTracked(),
                titleLanguage = options.titleLanguage,
                hidden = it.isAdult && !options.displayAdultContent,
            )
        }
    }.distinctUntilChanged().flowOn(dispatchers.default)

    override suspend fun load(mediaId: Int): Result<Unit> =
        remote.media(mediaId).onSuccess { database.catalogueDao().upsert(media = listOf(it)) }.map {}

    override suspend fun pickStatus(mediaId: Int, status: MediaListStatus, last: StatusPick?): StatusPick? {
        var pick: StatusPick? = null
        edits.edit(mediaId) { entry, media -> rules.pick(entry, media, status, last).also { pick = it }.after }
        return pick
    }
}
