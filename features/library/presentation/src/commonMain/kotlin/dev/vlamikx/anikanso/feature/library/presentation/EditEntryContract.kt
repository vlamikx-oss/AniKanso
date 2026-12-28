// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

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

    /** The title and its entry. The [status] and the [score] are null while it isn't in the Library. */
    data class Title(
        val media: MediaCard,
        val titleLanguage: TitleLanguage,
        val status: MediaListStatus?,
        val score: ScoreState?,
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
