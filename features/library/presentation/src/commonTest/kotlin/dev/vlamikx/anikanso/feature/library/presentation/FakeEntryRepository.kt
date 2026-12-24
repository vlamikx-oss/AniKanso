// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryRepository
import dev.vlamikx.anikanso.feature.library.domain.StatusPick
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Has one title, or none until it is loaded. A pick changes only the status of its entry. */
internal class FakeEntryRepository(title: EditableTitle? = editableTitle()) : EntryRepository {

    val title = MutableStateFlow(title)

    /** What each load gives, in turn. */
    val loads = ArrayDeque<CompletableDeferred<Result<EditableTitle>>>()

    /** The status of every pick, with the pick before it that it was given. */
    val picks = mutableListOf<Pair<MediaListStatus, StatusPick?>>()

    override fun title(mediaId: Int): Flow<EditableTitle?> = title

    override suspend fun load(mediaId: Int): Result<Unit> = loads.removeFirst().await().map { title.value = it }

    override suspend fun pickStatus(mediaId: Int, status: MediaListStatus, last: StatusPick?): StatusPick? {
        picks += status to last
        val before = title.value?.entry ?: return null
        val pick = StatusPick(before, before.copy(status = status))
        title.value = title.value?.copy(entry = pick.after)
        return pick
    }
}

/** Title 1, whose entry has this [status], or which isn't in the Library when that is null. */
internal fun editableTitle(status: MediaListStatus? = MediaListStatus.CURRENT, hidden: Boolean = false) = EditableTitle(
    media = libraryRow(id = 1, MediaListStatus.CURRENT).media,
    entry = status?.let { TrackedEntry.New.copy(status = it) },
    titleLanguage = TitleLanguage.ROMAJI,
    hidden = hidden,
)
