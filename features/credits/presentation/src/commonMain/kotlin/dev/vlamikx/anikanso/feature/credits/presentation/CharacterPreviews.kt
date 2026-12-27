// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.flowOf

@FormFactorPreviews
@Composable
internal fun CharacterInfoPreview() {
    CharacterPreview(PreviewPage)
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun CharacterInfoPureBlackPreview() {
    CharacterPreview(PreviewPage, pureBlack = true)
}

/** With every spoiler shown. */
@FormFactorPreviews
@Composable
internal fun CharacterRevealedPreview() {
    CharacterPreview(PreviewPage.copy(unfolded = Unfolded(spoilerNames = true, spoilers = persistentSetOf(0))))
}

/** Someone of whom AniList knows the name alone. */
@FormFactorPreviews
@Composable
internal fun CharacterSparsePreview() {
    val character = PersonCard(PersonKind.CHARACTER, 2, PersonName(first = "The Woman at the Harbour Lantern Museum"))
    CharacterPreview(PreviewPage.copy(character = character, info = CharacterInfo()))
}

@FormFactorPreviews
@Composable
internal fun CharacterMediaPreview() {
    CharacterPreview(PreviewPage.copy(tab = CharacterTab.Media))
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun CharacterMediaLoadMoreFailedPreview() {
    val offline = LoadState.Error(AppError.Network())
    CharacterPreview(PreviewPage.copy(tab = CharacterTab.Media), titles = 2, append = offline)
}

@FormFactorPreviews
@Composable
internal fun CharacterMediaLoadingPreview() {
    CharacterPreview(PreviewPage.copy(tab = CharacterTab.Media), titles = 0, refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun CharacterLoadingPreview() {
    CharacterPreview(CharacterState(isRead = true))
}

@FormFactorPreviews
@Composable
internal fun CharacterOfflinePreview() {
    CharacterPreview(CharacterState(isRead = true, missing = Missing.Failed(LoadFailure.Offline)))
}

/** What a list stored of the character, when the rest couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun CharacterCardOnlyPreview() {
    CharacterPreview(PreviewPage.copy(info = null, missing = Missing.Failed(LoadFailure.Offline)))
}

@Composable
private fun CharacterPreview(
    state: CharacterState,
    titles: Int = PREVIEW_TITLES,
    refresh: LoadState = Idle,
    append: LoadState = Idle,
    pureBlack: Boolean = false,
) {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = pureBlack) {
        CharacterScreen(
            media = flowOf(PagingData.from(PreviewRoles.take(titles), LoadStates(refresh, prepend = Idle, append)))
                .collectAsLazyPagingItems(),
            state = state,
            onEvent = {},
        )
    }
}

private val PreviewPage = CharacterState(
    isRead = true,
    character = PersonCard(
        kind = PersonKind.CHARACTER,
        id = 1,
        name = PersonName(first = "Mia", last = "Vale", native = "ミア・ヴェイル"),
        image = PersonImage(medium = "medium", large = "large"),
    ),
    info = CharacterInfo(
        alternativeNames = listOf("Keeper of the Lamp", "Mimi", "小灯", "Miss Vale"),
        spoilerNames = listOf("The Moon"),
        favourites = 23_417,
        birthday = PersonDate(month = 6, day = 26),
        age = "17-19",
        gender = "Female",
        bloodType = "B",
        description = "<p>Mia looks after the lamp at the end of the pier, as her grandmother did, and reads the " +
            "letters that nobody comes for.</p>\n<p>One night the lamp goes out. To light it again, she has to find " +
            "whoever wrote the first of the letters, " +
            "<span class='markdown_spoiler'><span>who was her all along</span></span>, before the last ferry leaves.</p>",
    ),
)

private val PreviewVoiceActors = listOf(
    PersonName(first = "Sayo", last = "Minakuchi"),
    PersonName(first = "Harumichi", last = "Tokunoe"),
).map { PersonCard(PersonKind.STAFF, 1, it, PersonImage("medium", "large")) }

private val PreviewRoles = List(PREVIEW_TITLES) { position ->
    val title = listOf(
        "The Lantern Keeper’s Apprentice",
        "Harbour Lights",
        "The Lantern Post Office at the End of the Pier",
        "Paper Moon",
    )[position % 4]
    CharacterMedia(
        position = position,
        media = MediaCard(
            id = position,
            type = MediaType.ANIME,
            format = null,
            status = null,
            isAdult = false,
            title = MediaTitle(title, null, null),
            cover = MediaCover("medium", "large", "extraLarge", "#e4a15d"),
            episodes = null,
            chapters = null,
            volumes = null,
            startYear = null,
            weightedScore = (88 - position).takeIf { position != 2 },
            genres = emptyList(),
            nextAiringEpisode = null,
        ),
        role = if (position < 2) CharacterRole.MAIN else CharacterRole.SUPPORTING,
        // Nobody speaks her in the manga.
        voiceActor = PreviewVoiceActors[position % 2].takeIf { position % 4 != 3 },
    )
}

private const val PREVIEW_TITLES = 18
private val Idle = LoadState.NotLoading(endOfPaginationReached = false)
