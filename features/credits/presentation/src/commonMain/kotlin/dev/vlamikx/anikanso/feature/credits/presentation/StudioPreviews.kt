// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.LoadStates
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.profile.api.Heart

@FormFactorPreviews
@Composable
internal fun StudioPreview() {
    PersonPreview(PreviewStudio.copy(favourite = Heart(isFavourite = true, canToggle = true)), PreviewProductions)
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun StudioLoadMoreFailedPreview() {
    val offline = LoadStates(Idle, prepend = Idle, append = LoadState.Error(AppError.Network()))
    PersonPreview(PreviewStudio, PreviewProductions.take(2), offline)
}

@FormFactorPreviews
@Composable
internal fun StudioLoadingPreview() {
    PersonPreview(
        state = PersonState(PersonKind.STUDIO, isRead = true),
        loadStates = LoadStates(LoadState.Loading, prepend = Idle, append = Idle),
    )
}

@FormFactorPreviews
@Composable
internal fun StudioOfflinePreview() {
    PersonPreview(PersonState(PersonKind.STUDIO, isRead = true, missing = Missing.Failed(LoadFailure.Offline)))
}

private val PreviewStudio = PersonState(
    kind = PersonKind.STUDIO,
    isRead = true,
    person = PersonCard(PersonKind.STUDIO, id = 1, name = PersonName(full = "Studio Paperlantern")),
    info = PersonInfo(favourites = 20_194),
)

private val PreviewProductions = List(PREVIEW_TITLES) { PersonMedia(it, previewTitle(it), Part.Studio) }
