// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind

/**
 * What the whole list [kind] of a title shows, apart from its items: those are Paging's, so the ViewModel gives them in a
 * stream of their own (ADR-0054).
 *
 * [context] is null until it has been read from the device, which is quick. [voiceActors] is the language that the voice
 * actors of a list of characters speak. [refreshing] is while someone waits for newer items. A Guest [can't
 * edit][canEdit] a title's entry.
 */
@Immutable
internal data class MediaListState(
    val kind: MediaListKind,
    val context: MediaListContext? = null,
    val voiceActors: VoiceActorLanguage? = null,
    val refreshing: Boolean = false,
    val canEdit: Boolean = false,
) {
    /** Nobody speaks the characters of a manga, whatever the language. A title may not be known until its list is. */
    val hasVoiceActors: Boolean
        get() = kind == MediaListKind.CHARACTERS && context?.media?.type == MediaType.ANIME
}

/** What a whole list reports to its ViewModel. */
internal sealed interface MediaListEvent {

    /** Fetch the list again from its start, however new it is. */
    data object Refresh : MediaListEvent

    /** Open the title [mediaId], a relation or a Recommendation. */
    data class TitleClicked(val mediaId: Int) : MediaListEvent

    data class PersonClicked(val kind: PersonKind, val id: Int) : MediaListEvent

    /** Open the sheet that edits the entry of the title [mediaId], or adds one. */
    data class EditEntryClicked(val mediaId: Int) : MediaListEvent

    /** Open the Settings, where the language of the voice actors is. */
    data object VoiceActorsClicked : MediaListEvent

    data object BackClicked : MediaListEvent
}

internal sealed interface MediaListSideEffect {

    /** The list has to load again: only the one who shows Paging's items can tell it to. */
    data object ReloadItems : MediaListSideEffect

    /** The refresh someone asked for failed, and the list still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : MediaListSideEffect

    data class OpenMedia(val mediaId: Int) : MediaListSideEffect

    data class OpenPerson(val kind: PersonKind, val id: Int) : MediaListSideEffect

    data class OpenEditEntry(val mediaId: Int) : MediaListSideEffect

    data object OpenSettings : MediaListSideEffect

    data object GoBack : MediaListSideEffect
}
