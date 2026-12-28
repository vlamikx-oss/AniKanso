// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.LoadStates
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import dev.vlamikx.anikanso.feature.credits.domain.YearsActive

@FormFactorPreviews
@Composable
internal fun StaffInfoPreview() {
    PersonPreview(PreviewStaff)
}

/** Someone who plays nobody, and of whom AniList knows the name alone. */
@FormFactorPreviews
@Composable
internal fun StaffSparsePreview() {
    val animator = PersonCard(PersonKind.STAFF, 2, PersonName(first = "Orochi"))
    PersonPreview(PreviewStaff.copy(person = animator, info = PersonInfo(), hasCharacters = false))
}

@FormFactorPreviews
@Composable
internal fun StaffMediaPreview() {
    PersonPreview(PreviewStaff.copy(pickedTab = PersonTab.Media), media = PreviewWork)
}

@FormFactorPreviews
@Composable
internal fun StaffCharactersPreview() {
    PersonPreview(PreviewStaff.copy(pickedTab = PersonTab.Characters), characters = PreviewCharacters)
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun StaffCharactersLoadMoreFailedPreview() {
    PersonPreview(
        state = PreviewStaff.copy(pickedTab = PersonTab.Characters),
        loadStates = LoadStates(Idle, prepend = Idle, append = LoadState.Error(AppError.Network())),
        characters = PreviewCharacters.take(2),
    )
}

@FormFactorPreviews
@Composable
internal fun StaffCharactersLoadingPreview() {
    PersonPreview(
        state = PreviewStaff.copy(pickedTab = PersonTab.Characters),
        loadStates = LoadStates(LoadState.Loading, prepend = Idle, append = Idle),
    )
}

@FormFactorPreviews
@Composable
internal fun StaffLoadingPreview() {
    PersonPreview(PersonState(PersonKind.STAFF, isRead = true))
}

/** What a list stored of the person, when the rest couldn't be fetched. */
@FormFactorPreviews
@Composable
internal fun StaffCardOnlyPreview() {
    val offline = Missing.Failed(LoadFailure.Offline)
    PersonPreview(PreviewStaff.copy(info = null, missing = offline, hasCharacters = false))
}

private val PreviewStaff = PersonState(
    kind = PersonKind.STAFF,
    isRead = true,
    person = PersonCard(
        kind = PersonKind.STAFF,
        id = 1,
        name = PersonName(first = "Sayo", last = "Minakuchi", native = "水口 小夜"),
        image = PersonImage(medium = "medium", large = "large"),
    ),
    info = PersonInfo(
        alternativeNames = listOf("Sayopi", "The Voice of the Pier"),
        favourites = 11_842,
        birthday = PersonDate(1984, 5, 16),
        dateOfDeath = PersonDate(2025, 11, 3),
        age = "41",
        gender = "Female",
        bloodType = "AB",
        yearsActive = YearsActive(2003, 2025),
        homeTown = "Lantern Bay, Sample Prefecture, Japan",
        occupations = listOf("Voice Actor", "Vocalist"),
        description = "<p>Sayo started out with letters that nobody comes for, and never missed a ferry.</p>",
    ),
    hasCharacters = true,
)

private val PreviewWork = List(PREVIEW_TITLES) { position ->
    val roles = when (position % 3) {
        0 -> listOf("Theme Song Performance (OP)")
        1 -> listOf("Director", "Storyboard (eps 1, 4, 9)", "Episode Director (eps 1, 9)")
        else -> listOf("Music")
    }
    PersonMedia(position, previewTitle(position), Part.Staff(roles))
}

private val PreviewCharacters = List(PREVIEW_TITLES) { position ->
    val name = listOf(
        PersonName(first = "Mia", last = "Vale"),
        PersonName(first = "The Woman at the Harbour Lantern Museum"),
        PersonName(first = "Tom"),
    )[position % 3]
    PlayedCharacter(
        position = position,
        character = PersonCard(PersonKind.CHARACTER, position, name, PersonImage("medium", "large")),
        title = PreviewTitles[position % PreviewTitles.size],
    )
}
