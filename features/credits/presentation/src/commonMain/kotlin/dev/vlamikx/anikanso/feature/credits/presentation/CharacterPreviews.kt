// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.layout.plus
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.paging.LoadState
import androidx.paging.LoadStates
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlinx.collections.immutable.persistentSetOf

@FormFactorPreviews
@Composable
internal fun CharacterInfoPreview() {
    CharacterPreview(PreviewPage.copy(favourite = Heart(isFavourite = true, canToggle = true)))
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun CharacterInfoPureBlackPreview() {
    CharacterPreview(PreviewPage.copy(favourite = Heart(isFavourite = false, canToggle = true)), pureBlack = true)
}

/** With every spoiler shown, and the heart disabled, as it is offline. */
@FormFactorPreviews
@Composable
internal fun CharacterRevealedPreview() {
    val unfolded = Unfolded(spoilerNames = true, spoilers = persistentSetOf(0))
    CharacterPreview(PreviewPage.copy(unfolded = unfolded, favourite = Heart(isFavourite = true, canToggle = false)))
}

/** Someone of whom AniList knows the name alone. */
@FormFactorPreviews
@Composable
internal fun CharacterSparsePreview() {
    val character = PersonCard(PersonKind.CHARACTER, 2, PersonName(first = "The Woman at the Harbour Lantern Museum"))
    CharacterPreview(PreviewPage.copy(person = character, info = PersonInfo()))
}

@FormFactorPreviews
@Composable
internal fun CharacterMediaPreview() {
    CharacterPreview(PreviewPage.copy(pickedTab = PersonTab.Media))
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun CharacterMediaLoadMoreFailedPreview() {
    val offline = LoadState.Error(AppError.Network())
    CharacterPreview(PreviewPage.copy(pickedTab = PersonTab.Media), titles = 2, append = offline)
}

@FormFactorPreviews
@Composable
internal fun CharacterMediaLoadingPreview() {
    CharacterPreview(PreviewPage.copy(pickedTab = PersonTab.Media), titles = 0, refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun CharacterLoadingPreview() {
    CharacterPreview(PersonState(PersonKind.CHARACTER, isRead = true))
}

@FormFactorPreviews
@Composable
internal fun CharacterOfflinePreview() {
    CharacterPreview(PersonState(PersonKind.CHARACTER, isRead = true, missing = Missing.Failed(LoadFailure.Offline)))
}

/** What a list stored of the character, when the rest couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun CharacterCardOnlyPreview() {
    CharacterPreview(PreviewPage.copy(info = null, missing = Missing.Failed(LoadFailure.Offline)))
}

@Composable
private fun CharacterPreview(
    state: PersonState,
    titles: Int = PREVIEW_TITLES,
    refresh: LoadState = Idle,
    append: LoadState = Idle,
    pureBlack: Boolean = false,
) = PersonPreview(state, PreviewRoles.take(titles), LoadStates(refresh, prepend = Idle, append), pureBlack = pureBlack)

private val PreviewPage = PersonState(
    kind = PersonKind.CHARACTER,
    isRead = true,
    person = PersonCard(
        kind = PersonKind.CHARACTER,
        id = 1,
        name = PersonName(first = "Mia", last = "Vale", native = "ミア・ヴェイル"),
        image = PersonImage(medium = "medium", large = "large"),
    ),
    info = PersonInfo(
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
    PersonMedia(
        position = position,
        media = previewTitle(position),
        part = Part.Character(
            role = if (position < 2) CharacterRole.MAIN else CharacterRole.SUPPORTING,
            // Nobody speaks her in the manga.
            voiceActor = PreviewVoiceActors[position % 2].takeIf { position % 4 != 3 },
        ),
    )
}
