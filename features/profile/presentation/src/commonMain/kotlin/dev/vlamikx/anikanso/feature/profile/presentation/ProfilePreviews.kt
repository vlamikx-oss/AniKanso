// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import kotlinx.collections.immutable.toImmutableList

@FormFactorPreviews
@Composable
internal fun ProfileScreenPreview() {
    ProfilePreview(PreviewPage)
}

@FormFactorPreviews
@Composable
internal fun ProfileSmileysPreview() {
    ProfilePreview(PreviewPage.copy(viewer = PreviewViewer.copy(scoreFormat = ScoreFormat.POINT_3)))
}

@FormFactorPreviews
@Composable
internal fun ProfileLoadingPreview() {
    ProfilePreview(ProfileState.Viewer())
}

/** Without a banner, an avatar or a page on AniList, as in the Offline sample, and with an empty manga list. */
@FormFactorPreviews
@Composable
internal fun ProfileEmptyPreview() {
    ProfilePreview(
        ProfileState.Viewer(
            viewer = PreviewViewer.copy(avatarMedium = null, avatarLarge = null, bannerImage = null, siteUrl = null),
            stats = StatsContent.Loaded(PreviewAnime.copy(meanScore = 0.0), Totals(0, 0, 0.0)),
        ),
    )
}

@FormFactorPreviews
@Composable
internal fun ProfileFailedPreview() {
    ProfilePreview(PreviewPage.copy(stats = StatsContent.Failed(LoadFailure.Offline)))
}

@FormFactorPreviews
@Composable
internal fun ProfileLapsedPreview() {
    ProfilePreview(PreviewPage.copy(lapsed = true))
}

/** Logged out by AniList before the first Stats came. */
@FormFactorPreviews
@Composable
internal fun ProfileLapsedWithoutStatsPreview() {
    ProfilePreview(PreviewPage.copy(lapsed = true, stats = StatsContent.Missing))
}

@FormFactorPreviews
@Composable
internal fun ProfileGuestPreview() {
    ProfilePreview(ProfileState.Guest)
}

@Composable
private fun ProfilePreview(state: ProfileState) {
    AniKansoPreview { ProfileScreen(state = state, onEvent = {}) }
}

private val PreviewViewer = ProfileViewer(
    name = "kanso_reader",
    // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
    avatarMedium = "https://example.com/avatar.png",
    avatarLarge = null,
    bannerImage = "https://example.com/banner.png",
    siteUrl = "https://example.com",
    scoreFormat = ScoreFormat.POINT_10_DECIMAL,
)

private val PreviewAnime = Totals(titles = 23, amount = 71_136, meanScore = 80.2)

private val PreviewPage = ProfileState.Viewer(
    viewer = PreviewViewer,
    stats = StatsContent.Loaded(PreviewAnime, manga = Totals(titles = 10, amount = 2_395, meanScore = 90.0)),
    favourites = PreviewFavouriteAnime.toImmutableList(),
)
