// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import kotlinx.collections.immutable.ImmutableSet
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
    ) : MediaState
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

/** What Media details reports to its ViewModel. */
internal sealed interface MediaEvent {

    /** Fetch the page again, however new it is. */
    data object Refresh : MediaEvent

    /** Try again, after nothing could be loaded. */
    data object Retry : MediaEvent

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

    data class PictureClicked(val picture: Picture) : Unfold

    data object PictureClosed : Unfold

    /** Opens something the page names. */
    sealed interface Open : MediaEvent

    data class GenreClicked(val genre: String) : Open

    data class TagClicked(val tag: String) : Open

    data object SeasonClicked : Open

    /** The trailer, a link in the synopsis or one to another site. */
    data class LinkClicked(val url: String) : Open

    data object BackClicked : MediaEvent

    data object OpenOnAniListClicked : MediaEvent

    /** Share the link, or copy it where nothing can be shared. */
    data object ShareClicked : MediaEvent

    data object LogInClicked : MediaEvent

    data object SettingsClicked : MediaEvent
}

internal sealed interface MediaSideEffect {

    /** The refresh someone asked for failed, and the page still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : MediaSideEffect

    /** The refresh someone asked for found no such title any more. The page still shows what it did. */
    data object GoneFromAniList : MediaSideEffect

    data object GoBack : MediaSideEffect

    /** Open a page on the web outside the app. */
    data class OpenPage(val url: String) : MediaSideEffect

    data class ShareLink(val url: String) : MediaSideEffect

    /** Search the [type] of media that has [genre]. */
    data class OpenGenre(val type: MediaType, val genre: String) : MediaSideEffect

    data class OpenTag(val type: MediaType, val tag: String) : MediaSideEffect

    data class OpenSeason(val season: Season) : MediaSideEffect

    data object OpenLogin : MediaSideEffect

    data object OpenSettings : MediaSideEffect
}
