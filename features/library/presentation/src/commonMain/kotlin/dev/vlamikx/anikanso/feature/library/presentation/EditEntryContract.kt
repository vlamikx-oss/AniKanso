// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure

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

    /** The title, and the [status] of its entry, which is null while it isn't in the Library. */
    data class Title(val media: MediaCard, val titleLanguage: TitleLanguage, val status: MediaListStatus?) :
        EditEntryState
}

/** What the user can do in the sheet. Each change is stored at once. */
internal sealed interface EditEntryEvent {

    /** Gives the entry another status. */
    data class StatusPicked(val status: MediaListStatus) : EditEntryEvent

    /** Adds the title to the Library. */
    data class AddPicked(val status: MediaListStatus) : EditEntryEvent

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
