// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.HeartState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/** What Media details shows. */
@Immutable
internal sealed interface MediaState {

    /** The device hasn't been read yet, which is quick. Nothing is drawn, so that the first thing drawn has its colours. */
    data object Opening : MediaState

    /** Nothing is stored, and it's being fetched. */
    data object Loading : MediaState

    /** Nothing is stored, and it couldn't be fetched. */
    data class Failed(val failure: LoadFailure) : MediaState

    /** Nothing is stored, and AniList has no such title. */
    data object NotFound : MediaState

    /** The title is adult, and adult content is off. A Guest can log in, and a Viewer can turn it on. */
    data class Hidden(val isGuest: Boolean) : MediaState

    /** The page of [media], named in [titleLanguage]. */
    data class Page(
        val media: MediaCard,
        val titleLanguage: TitleLanguage,
        val top: TopContent,
        /** The time the countdown to the next episode counts from. */
        val now: Instant,
        /** While someone waits for a newer page. */
        val refreshing: Boolean = false,
        /** Whether an adult title's pictures show sharp, for this visit, although such covers are blurred. */
        val revealed: Boolean = false,
        /** The time zone that the next episode's date and time are in. */
        val timeZone: TimeZone,
        val unfolded: Unfolded = Unfolded(),
        val lower: LowerContent = LowerContent(),
        /** Whether titles have an entry to edit. A Guest has no Library. */
        val canEdit: Boolean = false,
        /** The title in the Library. Null while the Library was never fetched, as nobody knows then whether it is in it. */
        val entry: EntryContent? = null,
        /** The title among the Viewer's Favourites. Null for a Guest, who has none. */
        val favourite: Heart? = null,
    ) : MediaState {

        /** The heart in the bar. Until the top of the page is there, nobody knows of a title that can't be a Favourite. */
        val heart: HeartState?
            get() = favourite?.let {
                val isBlocked = (top as? TopContent.Loaded)?.top?.isFavouriteBlocked == true
                HeartState(it.isFavourite, isOnline = it.canToggle, isBlocked = isBlocked)
            }
    }
}

/** What the page shows of the title in the Library. */
@Immutable
internal sealed interface EntryContent {

    /** Nobody is logged in, so there is no Library. */
    data object Guest : EntryContent

    data object NotInLibrary : EntryContent

    data class InLibrary(val item: LibraryItem) : EntryContent
}

/** What someone opened on the page, for this visit. */
@Immutable
internal data class Unfolded(
    /** Whether the synopsis has all of its lines. */
    val synopsis: Boolean = false,
    /** The spoilers in the synopsis that are shown, counted from 0. */
    val spoilers: ImmutableSet<Int> = persistentSetOf(),
    /** Whether every fact shows, and not only the most important ones. */
    val info: Boolean = false,
    /** Whether every tag shows, and not only the first ones. Those that are spoilers go by [spoilerTags]. */
    val allTags: Boolean = false,
    val spoilerTags: Boolean = false,
    /** The same for the openings and endings. */
    val allThemeSongs: Boolean = false,
    val spoilerThemeSongs: Boolean = false,
    /** The picture that takes the whole window. */
    val picture: Picture? = null,
)

/** The pictures of a title that can be seen whole. */
internal enum class Picture { Cover, Banner }

/** What the top of the page shows that no list knows. A list may have stored the card alone. */
@Immutable
internal sealed interface TopContent {
    data object Loading : TopContent

    data class Failed(val failure: LoadFailure) : TopContent

    data object NotFound : TopContent

    /** A later failure doesn't take it away. */
    data class Loaded(val top: MediaTop) : TopContent
}

/** What the page shows of the people, the other titles and the stats, which are fetched as they come near. */
@Immutable
internal data class LowerContent(
    /** Null while none of them is known. */
    val sections: MediaSections? = null,
    /** Why those that aren't known couldn't be fetched. */
    val failure: LoadFailure? = null,
    /** The openings and endings. Empty when there are none, and also while nobody knows. */
    val themeSongs: ImmutableList<ThemeSong> = persistentListOf(),
) {
    /** Whether any of them is still to come. */
    val isLoading: Boolean get() = failure == null && !sections.isComplete
}

/** Whether all of them were fetched, although some may have nothing in them. */
internal val MediaSections?.isComplete: Boolean
    get() = this != null && characters != null && staff != null && relations != null && recommendations != null &&
        stats != null

/** What Media details reports to its ViewModel. */
internal sealed interface MediaEvent {

    /** Fetch the page again, however new it is. */
    data object Refresh : MediaEvent

    /** Try again, after nothing could be loaded. */
    data object Retry : MediaEvent

    /** What the people and the other titles ask for. */
    sealed interface Lower : MediaEvent

    /** Whoever reads the page will soon reach the people and the other titles. */
    data object LowerSectionsNear : Lower

    /** Try again to fetch them. */
    data object LowerSectionsRetry : Lower

    /** A minute passed on screen, or the page came back on it. */
    data object MinutePassed : MediaEvent

    /** Show the blurred pictures sharp. */
    data object BlurredClicked : MediaEvent

    /** Shows or hides a part of the page. */
    sealed interface Unfold : MediaEvent

    /** Show all of the synopsis, or only its first lines again. */
    data object SynopsisToggled : Unfold

    /** Show the spoiler [index] of the synopsis, counted from 0. */
    data class SpoilerClicked(val index: Int) : Unfold

    /** Show all of the facts, or only the most important ones again. */
    data object InfoToggled : Unfold

    data object AllTagsToggled : Unfold

    data object SpoilerTagsToggled : Unfold

    data object AllThemeSongsToggled : Unfold

    data object SpoilerThemeSongsToggled : Unfold

    data class PictureClicked(val picture: Picture) : Unfold

    data object PictureClosed : Unfold

    /** Opens something the page names. */
    sealed interface Open : MediaEvent

    data class GenreClicked(val genre: String) : Open

    data class TagClicked(val tag: String) : Open

    data object SeasonClicked : Open

    /** The trailer, an opening or ending, a link in the synopsis or one to another site. */
    data class LinkClicked(val url: String) : Open

    /** A title among the relations or the Recommendations. */
    data class TitleClicked(val mediaId: Int) : Open

    /** Someone in the cards of the characters and the staff, or a studio. */
    data class PersonClicked(val kind: PersonKind, val id: Int) : Open

    /** Open the sheet that edits the entry of the title [mediaId], or adds one. */
    data class EditEntryClicked(val mediaId: Int) : Open

    /** Open the whole list of what a card shows the start of. */
    data class SeeAllClicked(val kind: MediaListKind) : Open

    /** Changes what the Viewer has of the title. */
    sealed interface Track : MediaEvent

    /** One more episode or chapter. */
    data object PlusOneClicked : Track

    /** Make the title a Favourite, or no longer one. */
    data object HeartClicked : Track

    /** Add the title to the Library with this [status]. */
    data class AddClicked(val status: MediaListStatus) : Track

    /** Leads away, whether there is a page or not. */
    sealed interface Leave : MediaEvent

    data object BackClicked : Leave

    data object OpenOnAniListClicked : MediaEvent

    /** Share the link, or copy it where nothing can be shared. */
    data object ShareClicked : MediaEvent

    data object LogInClicked : Leave

    data object SettingsClicked : Leave
}

internal sealed interface MediaSideEffect {

    /** Opens another page of the app. */
    sealed interface Navigate : MediaSideEffect

    /** The refresh someone asked for failed, and the page still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : MediaSideEffect

    /** The refresh someone asked for found no such title any more. The page still shows what it did. */
    data object GoneFromAniList : MediaSideEffect

    data object GoBack : MediaSideEffect

    /** AniList no longer accepts the login, so the heart that was tapped couldn't be saved. */
    data object LogInToSave : MediaSideEffect

    /** A +1 completed the entry of [title]. One that isn't [scored] can be now. */
    data class Completed(val mediaId: Int, val title: String, val scored: Boolean) : MediaSideEffect

    /** Open a page on the web outside the app. */
    data class OpenPage(val url: String) : MediaSideEffect

    data class ShareLink(val url: String) : MediaSideEffect

    /** Search the [type] of media that has [genre]. */
    data class OpenGenre(val type: MediaType, val genre: String) : Navigate

    data class OpenTag(val type: MediaType, val tag: String) : Navigate

    data class OpenSeason(val season: Season) : Navigate

    /** Open the page of another title. */
    data class OpenMedia(val mediaId: Int) : Navigate

    data class OpenPerson(val kind: PersonKind, val id: Int) : Navigate

    data class OpenEditEntry(val mediaId: Int) : Navigate

    /** Open the whole list [kind] of the title [mediaId]. */
    data class OpenList(val mediaId: Int, val kind: MediaListKind) : Navigate

    data object OpenLogin : Navigate

    data object OpenSettings : Navigate
}
