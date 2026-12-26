// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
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
    ) : MediaState
}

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

    /** Open the title's page on anilist.co in the browser. */
    data class OpenPage(val url: String) : MediaSideEffect

    data class ShareLink(val url: String) : MediaSideEffect

    data object OpenLogin : MediaSideEffect

    data object OpenSettings : MediaSideEffect
}
