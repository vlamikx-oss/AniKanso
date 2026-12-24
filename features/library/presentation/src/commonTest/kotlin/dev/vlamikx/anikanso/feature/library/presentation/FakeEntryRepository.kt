// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryRepository
import dev.vlamikx.anikanso.feature.library.domain.EntryScore
import dev.vlamikx.anikanso.feature.library.domain.StatusPick
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.domain.picked
import dev.vlamikx.anikanso.feature.library.domain.withSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Has one title, or none until it is loaded. A pick of a status changes only that of its entry. */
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

    override suspend fun pickScore(mediaId: Int, shown: Double?) = score { it.picked(shown) }

    override suspend fun pickSectionScore(mediaId: Int, section: String, value: Double) =
        score { it.withSection(section, value) }

    private fun score(rule: (EntryScore) -> EntryScore) =
        title.update { title -> title?.copy(score = title.score?.let(rule)) }
}

/** Title 1, whose entry has this [status], or which isn't in the Library when that is null. */
internal fun editableTitle(status: MediaListStatus? = MediaListStatus.CURRENT, hidden: Boolean = false) = EditableTitle(
    media = libraryRow(id = 1, MediaListStatus.CURRENT).media,
    entry = status?.let { TrackedEntry.New.copy(status = it) },
    score = status?.let { EntryScore(raw = 73, ScoreFormat.POINT_10) },
    titleLanguage = TitleLanguage.ROMAJI,
    hidden = hidden,
)
