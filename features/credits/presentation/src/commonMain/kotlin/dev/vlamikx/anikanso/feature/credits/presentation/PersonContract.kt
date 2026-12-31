// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/**
 * What the page of a character, a staff member or a studio shows. A list may have stored the [person] alone, whose name
 * and portrait show while the rest is fetched. The titles and the characters are Paging's, and the ViewModel gives them
 * out beside this.
 */
@Immutable
internal data class PersonState(
    val kind: PersonKind,
    /** Whether the device was read, which is quick. Before that nothing is drawn, so that nothing flashes. */
    val isRead: Boolean = false,
    val person: PersonCard? = null,
    val info: PersonInfo? = null,
    /** Why what isn't there couldn't be fetched. Null while it is on its way, and once all of it is there. */
    val missing: Missing? = null,
    val nameLanguage: StaffNameLanguage? = null,
    val titleLanguage: TitleLanguage? = null,
    /** The tab that someone asked for. The [tab] is the one they see. */
    val pickedTab: PersonTab = PersonTab.Info,
    /** Whether a staff member plays someone. */
    val hasCharacters: Boolean = false,
    /** While someone waits for a newer page. */
    val refreshing: Boolean = false,
    val unfolded: Unfolded = Unfolded(),
    /** Whether titles have an entry to edit. A Guest has no Library. */
    val canEdit: Boolean = false,
    /** The person among the Viewer's Favourites. Null for a Guest, who has none. */
    val favourite: Heart? = null,
) {
    /** The heart in the header. Until the Info is there, nobody knows of someone who can't be a Favourite. */
    val heart: HeartState?
        get() = favourite?.let {
            HeartState(it.isFavourite, isOnline = it.canToggle, isBlocked = info?.isFavouriteBlocked == true)
        }

    /** The tabs there are. A studio has none: its page is the titles. */
    val tabs: ImmutableList<PersonTab>
        get() = when (kind) {
            PersonKind.CHARACTER -> persistentListOf(PersonTab.Info, PersonTab.Media)

            PersonKind.STAFF -> PersonTab.entries.filter {
                it != PersonTab.Characters || hasCharacters
            }.toImmutableList()

            PersonKind.STUDIO -> persistentListOf()
        }

    val tab: PersonTab
        get() = when (kind) {
            PersonKind.STUDIO -> PersonTab.Media
            else -> pickedTab.takeIf { it in tabs } ?: PersonTab.Info
        }
}

internal enum class PersonTab { Info, Media, Characters }

/** Why a part of the page isn't there. */
@Immutable
internal sealed interface Missing {
    /** AniList has no such person. */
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

/** What the page reports to its ViewModel. */
internal sealed interface PersonEvent {

    /** Fetch the page again, however new it is. */
    data object Refresh : PersonEvent

    /** Try again to fetch what is missing. */
    data object Retry : PersonEvent

    data class TabPicked(val tab: PersonTab) : PersonEvent

    /** Shows or hides a part of the page. */
    sealed interface Unfold : PersonEvent

    data object SpoilerNamesClicked : Unfold

    /** Show the spoiler [index] of the description, counted from 0. */
    data class SpoilerClicked(val index: Int) : Unfold

    data object PortraitClicked : Unfold

    data object PortraitClosed : Unfold

    /** Make the person a Favourite, or no longer one. */
    data object HeartClicked : PersonEvent

    /** A link in the description. */
    data class LinkClicked(val url: String) : PersonEvent

    data class TitleClicked(val mediaId: Int) : PersonEvent

    /** A character that a staff member plays, or who speaks a character. */
    data class PersonClicked(val kind: PersonKind, val id: Int) : PersonEvent

    /** Open the sheet that edits the entry of the title [mediaId], or adds one. */
    data class EditEntryClicked(val mediaId: Int) : PersonEvent

    data object OpenOnAniListClicked : PersonEvent

    /** Share the link, or copy it where nothing can be shared. */
    data object ShareClicked : PersonEvent

    data object BackClicked : PersonEvent
}

internal sealed interface PersonSideEffect {

    /** The refresh someone asked for failed, and the page still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : PersonSideEffect

    /** The refresh someone asked for found no such person any more. The page still shows what it did. */
    data object GoneFromAniList : PersonSideEffect

    /** Open a page on the web outside the app. */
    data class OpenPage(val url: String) : PersonSideEffect

    data class ShareLink(val url: String) : PersonSideEffect

    data class OpenMedia(val mediaId: Int) : PersonSideEffect

    data class OpenPerson(val kind: PersonKind, val id: Int) : PersonSideEffect

    data class OpenEditEntry(val mediaId: Int) : PersonSideEffect

    data object GoBack : PersonSideEffect

    /** AniList no longer accepts the login, so the heart that was tapped couldn't be saved. */
    data object LogInToSave : PersonSideEffect
}
