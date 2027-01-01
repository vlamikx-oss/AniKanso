// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.collections.immutable.ImmutableList

/** What Favourites shows, which depends on who is using the app. */
@Immutable
internal sealed interface FavouritesState {

    /** Nobody is logged in: the login card. */
    data object Guest : FavouritesState

    /** The Viewer's tabs, also while their Session is [lapsed]. */
    data class Viewer(
        val lapsed: Boolean = false,
        val tab: FavouriteKind = FavouriteKind.ANIME,
        /** What [tab] shows, or null for the moment until the device was read. */
        val content: FavouritesContent? = null,
        /** While someone waits for newer Favourites. */
        val refreshing: Boolean = false,
        /** Whether AniList can be reached, which a new order needs. */
        val isOnline: Boolean = true,
        /** While [tab] is being put in order. */
        val order: EditOrder? = null,
    ) : FavouritesState
}

/** How far the Viewer is with putting a tab in order. */
@Immutable
internal sealed interface EditOrder {
    /** All of its kind are being fetched first. The tab is as it was until they are here. */
    data object Loading : EditOrder

    /** The Viewer moves the [items], whose order is saved only once they are done. */
    data class Editing(
        val items: ImmutableList<Favourite>,
        val titleLanguage: TitleLanguage,
        val nameLanguage: StaffNameLanguage,
    ) : EditOrder
}

/** What is in a tab. */
@Immutable
internal sealed interface FavouritesContent {
    /** Nothing is stored yet, and it's being fetched. */
    data object Loading : FavouritesContent

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : FavouritesContent

    /** Nothing is stored, and a lapsed Session can't fetch it. The banner says what to do. */
    data object Missing : FavouritesContent

    /** The Viewer has none of this kind. */
    data object Empty : FavouritesContent

    /** The Favourites in the Viewer's order, and what is below the last one while the rest is still to come. */
    data class Loaded(
        val items: ImmutableList<Favourite>,
        val end: ListEnd,
        val titleLanguage: TitleLanguage,
        val nameLanguage: StaffNameLanguage,
    ) : FavouritesContent
}

/** What Favourites reports to its ViewModel. */
internal sealed interface FavouritesEvent {

    /** Favourites came on screen, for the first time or again. Old ones are fetched again then. */
    data object Shown : FavouritesEvent

    data class TabPicked(val tab: FavouriteKind) : FavouritesEvent

    /** Fetch the tab's Favourites again, however new they are. */
    data object Refresh : FavouritesEvent

    /** Try again, after nothing or not all could be loaded. */
    data object Retry : FavouritesEvent

    data class MediaClicked(val id: Int) : FavouritesEvent

    data class PersonClicked(val kind: PersonKind, val id: Int) : FavouritesEvent

    /** Put the open tab in order. */
    data object EditOrderClicked : FavouritesEvent

    /** One was moved, and the tab is to be in this order. */
    data class OrderChanged(val items: ImmutableList<Favourite>) : FavouritesEvent

    /** Save the new order. */
    data object OrderDone : FavouritesEvent

    /** Forget the new order. */
    data object OrderCancelled : FavouritesEvent

    data object LogInClicked : FavouritesEvent

    data object BackClicked : FavouritesEvent
}

internal sealed interface FavouritesSideEffect {

    /** The refresh someone asked for failed, and the tab still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : FavouritesSideEffect

    /** A refresh needs the Viewer to log in again first. */
    data object LogInToRefresh : FavouritesSideEffect

    /** Nothing can be put in order, because the tab couldn't be fetched. */
    data class EditOrderFailed(val failure: LoadFailure) : FavouritesSideEffect

    /** The order can't be saved before the Viewer has logged in again. */
    data object LogInToSave : FavouritesSideEffect

    data class OpenMedia(val id: Int) : FavouritesSideEffect

    data class OpenPerson(val kind: PersonKind, val id: Int) : FavouritesSideEffect

    data object OpenLogin : FavouritesSideEffect

    data object GoBack : FavouritesSideEffect
}
