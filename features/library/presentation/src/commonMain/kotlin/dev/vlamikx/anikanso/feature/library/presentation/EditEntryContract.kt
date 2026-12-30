// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

/** What the sheet of one title shows. */
@Immutable
internal sealed interface EditEntryState {

    /** The device doesn't know the title yet, and is asking AniList. */
    data object Loading : EditEntryState

    /** Nobody is logged in: the login card. */
    data object Guest : EditEntryState

    /** The device doesn't know the title, and AniList didn't give it. */
    data class Failed(val failure: LoadFailure) : EditEntryState

    /** The title is adult, and the Viewer has those off. */
    data object AdultHidden : EditEntryState

    /** The title and its [entry]. That and the [score] are null while it isn't in the Library. */
    data class Title(
        val media: MediaCard,
        val titleLanguage: TitleLanguage,
        val entry: TrackedEntry?,
        val score: ScoreState?,
        /** Empty when there are none. */
        val notes: String,
        /** Null while it isn't in the Library. */
        val listing: ListingState?,
        /** The day that a date is picked from while none is set. */
        val today: LocalDate,
    ) : EditEntryState
}

/** The score of the entry, in the Viewer's Score [format]. */
@Immutable
internal data class ScoreState(
    val format: ScoreFormat,
    /** Null while it is unscored. */
    val shown: Double?,
    /** The score of each section. Empty for a Viewer who doesn't score by section. */
    val sections: ImmutableList<SectionScore> = persistentListOf(),
)

/** Where the entry shows besides under its status, and to whom. */
@Immutable
internal data class ListingState(
    /** The Viewer's Custom lists for this type of media. Empty for a Viewer who has none. */
    val customLists: ImmutableList<CustomListChoice> = persistentListOf(),
    val hidden: Boolean = false,
    /** It was hidden at some time while the sheet was open. */
    val wasHidden: Boolean = hidden,
    val private: Boolean = false,
) {
    /** Whether the sheet offers to hide it, which makes little sense without a Custom list. */
    val canHide: Boolean get() = customLists.isNotEmpty() || wasHidden

    /** Hidden, and in no Custom list that would show it. */
    val onlyInSearch: Boolean get() = hidden && customLists.none { it.isIn }
}

/** What the user can do in the sheet. Each change is stored at once. */
internal sealed interface EditEntryEvent {

    /** Gives the entry another status. */
    data class StatusPicked(val status: MediaListStatus) : EditEntryEvent

    /** Adds the title to the Library. */
    data class AddPicked(val status: MediaListStatus) : EditEntryEvent

    /** Scores the entry with what its control shows then, or clears the score with null. */
    data class ScorePicked(val shown: Double?) : EditEntryEvent

    /** Scores one [section] of the entry, or clears that with 0. */
    data class SectionScorePicked(val section: String, val value: Double) : EditEntryEvent

    /** Sets something else of the entry. */
    data class EntryChanged(val change: EntryChange) : EditEntryEvent

    /** The notes are being typed. They are stored once that pauses. */
    data class NotesTyped(val notes: String) : EditEntryEvent

    /** The field of the notes is gone, and these are the last ones in it. */
    data class NotesLeft(val notes: String) : EditEntryEvent

    /** Changes where the entry shows. */
    data class ListingChanged(val change: ListingChange) : EditEntryEvent

    data object RemoveClicked : EditEntryEvent

    data object RetryClicked : EditEntryEvent

    data object LogInClicked : EditEntryEvent

    data object SettingsClicked : EditEntryEvent
}

internal sealed interface EditEntrySideEffect {

    data object Close : EditEntrySideEffect

    data object OpenLogin : EditEntrySideEffect

    data object OpenSettings : EditEntrySideEffect
}
