// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.CoverTheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.media.coverColor

/** On the page: the card is between the hero and the numbers. */
@FormFactorPreviews
@Composable
internal fun MediaInLibraryPreview() {
    MediaPreview(PreviewPage.copy(canEdit = true, entry = EntryContent.InLibrary(PreviewItem)))
}

@FormFactorPreviews
@Composable
internal fun MediaNotInLibraryPreview() {
    MediaPreview(PreviewPage.copy(canEdit = true, entry = EntryContent.NotInLibrary))
}

@FormFactorPreviews
@Composable
internal fun MediaGuestPreview() {
    MediaPreview(PreviewPage.copy(entry = EntryContent.Guest))
}

/** Scored, unscored with nothing more out, and completed. */
@FormFactorPreviews
@Composable
internal fun EntryCardPreview() {
    val items = listOf(
        PreviewItem,
        PreviewItem.copy(progress = 6, scoreRaw = 0),
        PreviewItem.copy(status = MediaListStatus.COMPLETED, progress = 12, scoreFormat = ScoreFormat.POINT_3),
        PreviewItem.copy(status = MediaListStatus.REPEATING, scoreFormat = ScoreFormat.POINT_5),
    )
    EntryCardsPreview {
        for (item in items) EntryCard(PreviewMedia, EntryContent.InLibrary(item), onEvent = {})
    }
}

/** The card of a title that isn't in the Library, and what its menu has: a preview can't draw a menu that is open. */
@FormFactorPreviews
@Composable
internal fun EntryCardMenuPreview() {
    EntryCardsPreview {
        EntryCard(PreviewMedia, EntryContent.NotInLibrary, onEvent = {})
        Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceContainer) {
            OtherStatuses(MediaType.ANIME, onPick = {})
        }
    }
}

@Composable
private fun EntryCardsPreview(cards: @Composable () -> Unit) {
    CardPreview {
        CoverTheme(PreviewMedia.coverColor()) {
            Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) { cards() }
        }
    }
}

private val PreviewItem = LibraryItem(
    media = PreviewMedia,
    status = MediaListStatus.CURRENT,
    progress = 5,
    scoreRaw = 85,
    scoreFormat = ScoreFormat.POINT_10_DECIMAL,
    titleLanguage = TitleLanguage.ENGLISH,
    airedEpisodes = 6,
)
