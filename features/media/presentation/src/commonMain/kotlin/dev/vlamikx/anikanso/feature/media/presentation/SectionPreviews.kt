// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.persistentSetOf

// Each card alone, because the whole page is longer than a window. They scroll as the page does.

/** Its first lines, with the spoiler hidden. */
@FormFactorPreviews
@Composable
internal fun SynopsisPreview() {
    CardPreview { SynopsisCard(PreviewPage, PreviewTop, onEvent = {}) }
}

/** All of it, with the spoiler shown. */
@FormFactorPreviews
@Composable
internal fun SynopsisUnfoldedPreview() {
    val page = PreviewPage.copy(unfolded = Unfolded(synopsis = true, spoilers = persistentSetOf(0)))
    CardPreview { SynopsisCard(page, PreviewTop, onEvent = {}) }
}

@FormFactorPreviews
@Composable
internal fun InfoPreview() {
    CardPreview { InfoCard(PreviewPage, PreviewTop, onEvent = {}) }
}

/** Every tag, below the few facts of a title that AniList knows little about. */
@FormFactorPreviews
@Composable
internal fun InfoTagsPreview() {
    val page = PreviewPage.copy(
        media = PreviewMedia.copy(episodes = null, nextAiringEpisode = null),
        unfolded = Unfolded(allTags = true, spoilerTags = true),
    )
    val top = PreviewTop.copy(
        duration = null,
        startDate = null,
        endDate = null,
        season = null,
        producers = emptyList(),
        synonyms = emptyList(),
    )
    CardPreview { InfoCard(page, top, onEvent = {}) }
}

@FormFactorPreviews
@Composable
internal fun LinksPreview() {
    CardPreview { LinksCard(PreviewTop.links, onEvent = {}) }
}

@Composable
private fun CardPreview(card: @Composable () -> Unit) {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane(Modifier.verticalScroll(rememberScrollState())) {
                Box(Modifier.padding(AniKansoTheme.spacing.medium)) { card() }
            }
        }
    }
}
