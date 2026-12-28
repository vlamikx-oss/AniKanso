// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import dev.vlamikx.anikanso.core.model.MediaType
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

/** Every fact. */
@FormFactorPreviews
@Composable
internal fun InfoUnfoldedPreview() {
    CardPreview { InfoCard(PreviewPage.copy(unfolded = Unfolded(info = true)), PreviewTop, onEvent = {}) }
}

/** The first tags, with the others and the spoilers hidden. */
@FormFactorPreviews
@Composable
internal fun TagsPreview() {
    CardPreview { TagsCard(PreviewTop.tags, Unfolded(), onEvent = {}) }
}

@FormFactorPreviews
@Composable
internal fun TagsUnfoldedPreview() {
    CardPreview { TagsCard(PreviewTop.tags, Unfolded(allTags = true, spoilerTags = true), onEvent = {}) }
}

/** Where to watch it, and the other links. */
@FormFactorPreviews
@Composable
internal fun LinksPreview() {
    CardPreview {
        Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
            StreamingCard(MediaType.ANIME, PreviewTop.links, onEvent = {})
            LinksCard(PreviewTop.links, onEvent = {})
        }
    }
}

@Composable
internal fun CardPreview(card: @Composable () -> Unit) {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane(Modifier.verticalScroll(rememberScrollState())) {
                Box(Modifier.padding(AniKansoTheme.spacing.medium)) { card() }
            }
        }
    }
}
