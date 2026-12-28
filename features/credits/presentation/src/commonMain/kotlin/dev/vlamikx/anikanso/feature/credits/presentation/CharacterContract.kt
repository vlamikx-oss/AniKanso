// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

/**
 * What a character's page shows. A list may have stored the [character] alone, whose name and portrait show while the
 * rest is fetched. The titles are Paging's, and the ViewModel gives them out beside this.
 */
@Immutable
internal data class CharacterState(
    /** Whether the device was read, which is quick. Before that nothing is drawn, so that nothing flashes. */
    val isRead: Boolean = false,
    val character: PersonCard? = null,
    val info: CharacterInfo? = null,
    /** Why what isn't there couldn't be fetched. Null while it is on its way, and once all of it is there. */
    val missing: Missing? = null,
    val nameLanguage: StaffNameLanguage? = null,
    val titleLanguage: TitleLanguage? = null,
    val tab: CharacterTab = CharacterTab.Info,
    /** While someone waits for a newer page. */
    val refreshing: Boolean = false,
    val unfolded: Unfolded = Unfolded(),
    /** Whether titles have an entry to edit. A Guest has no Library. */
    val canEdit: Boolean = false,
)

internal enum class CharacterTab { Info, Media }

/** Why a part of the page isn't there. */
@Immutable
internal sealed interface Missing {
    /** AniList has no such character. */
    data object NotFound : Missing

    data class Failed(val failure: LoadFailure) : Missing
}

/** What someone opened on the page, for this visit. */
@Immutable
internal data class Unfolded(
    /** Whether the names that give something away show. */
    val spoilerNames: Boolean = false,
    /** The spoilers in the description that are shown, counted from 0. */
    val spoilers: ImmutableSet<Int> = persistentSetOf(),
    /** Whether the portrait takes the whole window. */
    val portrait: Boolean = false,
)

/** What a character's page reports to its ViewModel. */
internal sealed interface CharacterEvent {

    /** Fetch the page again, however new it is. */
    data object Refresh : CharacterEvent

    /** Try again to fetch what is missing. */
    data object Retry : CharacterEvent

    data class TabPicked(val tab: CharacterTab) : CharacterEvent

    /** Shows or hides a part of the page. */
    sealed interface Unfold : CharacterEvent

    data object SpoilerNamesClicked : Unfold

    /** Show the spoiler [index] of the description, counted from 0. */
    data class SpoilerClicked(val index: Int) : Unfold

    data object PortraitClicked : Unfold

    data object PortraitClosed : Unfold

    /** A link in the description. */
    data class LinkClicked(val url: String) : CharacterEvent

    data class TitleClicked(val mediaId: Int) : CharacterEvent

    /** Open the sheet that edits the entry of the title [mediaId], or adds one. */
    data class EditEntryClicked(val mediaId: Int) : CharacterEvent

    data object OpenOnAniListClicked : CharacterEvent

    /** Share the link, or copy it where nothing can be shared. */
    data object ShareClicked : CharacterEvent

    data object BackClicked : CharacterEvent
}

internal sealed interface CharacterSideEffect {

    /** The refresh someone asked for failed, and the page still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : CharacterSideEffect

    /** The refresh someone asked for found no such character any more. The page still shows what it did. */
    data object GoneFromAniList : CharacterSideEffect

    /** Open a page on the web outside the app. */
    data class OpenPage(val url: String) : CharacterSideEffect

    data class ShareLink(val url: String) : CharacterSideEffect

    data class OpenMedia(val mediaId: Int) : CharacterSideEffect

    data class OpenEditEntry(val mediaId: Int) : CharacterSideEffect

    data object GoBack : CharacterSideEffect
}
