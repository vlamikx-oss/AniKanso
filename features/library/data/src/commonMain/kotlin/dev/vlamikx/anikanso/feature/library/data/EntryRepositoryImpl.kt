// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.EntryRepository
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.domain.StatusPick
import dev.vlamikx.anikanso.feature.library.domain.picked
import dev.vlamikx.anikanso.feature.library.domain.withSection
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/** Reads one title from the tables, and edits its entry there. */
@ContributesBinding(AppScope::class)
@Inject
internal class EntryRepositoryImpl(
    private val database: AppDatabase,
    private val remote: LibraryRemoteDataSource,
    private val edits: RuledEdits,
    private val dispatchers: DispatcherProvider,
) : EntryRepository {

    /** It reads an adult title even while those are off, to say that it is hidden rather than missing. */
    override fun title(mediaId: Int): Flow<EditableTitle?> = combine(
        database.catalogueDao().media(mediaId, showAdult = true),
        database.libraryDao().entriesWithStatusOrOf(emptySet(), setOf(mediaId), showAdult = true),
        database.libraryDao().customListsOf(mediaId),
        database.viewerDao().viewer(),
    ) { media, entries, customLists, viewer ->
        media?.let {
            val entry = entries.singleOrNull()?.entry
            val options = viewer?.optionValues() ?: ViewerOptionValues.Guest
            EditableTitle(
                media = it.toCard(),
                entry = entry?.toTracked(),
                score = viewer?.let { entry?.toScore(viewer) },
                notes = entry?.notes.orEmpty(),
                listing = entry?.toListing(viewer?.customLists(it.type).orEmpty(), customLists.toSet()),
                titleLanguage = options.titleLanguage,
                hidden = it.isAdult && !options.displayAdultContent,
                today = edits.rules.today(),
            )
        }
    }.distinctUntilChanged().flowOn(dispatchers.default)

    override suspend fun load(mediaId: Int): Result<Unit> =
        remote.media(mediaId).onSuccess { database.catalogueDao().upsert(media = listOf(it)) }.map {}

    override suspend fun pickStatus(mediaId: Int, status: MediaListStatus, last: StatusPick?): StatusPick? {
        var pick: StatusPick? = null
        edits.edit(mediaId) { entry, media -> edits.rules.pick(entry, media, status, last).also { pick = it }.after }
        return pick
    }

    override suspend fun change(mediaId: Int, change: EntryChange) {
        edits.edit(mediaId) { entry, media -> edits.rules.change(entry, media, change) }
    }

    override suspend fun writeNotes(mediaId: Int, notes: String) = edits.editNotes(mediaId, notes)

    override suspend fun changeListing(mediaId: Int, change: ListingChange) = edits.editListing(mediaId, change)

    override suspend fun pickScore(mediaId: Int, shown: Double?) = edits.editScore(mediaId) { it.picked(shown) }

    override suspend fun pickSectionScore(mediaId: Int, section: String, value: Double) =
        edits.editScore(mediaId) { it.withSection(section, value) }
}
