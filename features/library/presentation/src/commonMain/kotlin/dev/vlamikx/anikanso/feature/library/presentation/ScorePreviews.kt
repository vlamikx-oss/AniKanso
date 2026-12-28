// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ModalSheetPreviewFrame
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.shownScore
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The five controls, for a raw score of 75. */
@FormFactorPreviews
@Composable
internal fun ScoreControlsPreview() = ScoreRowsPreview { ScoreState(it, it.shownScore(raw = 75)) }

@FormFactorPreviews
@Composable
internal fun ScoreControlsUnscoredPreview() = ScoreRowsPreview { ScoreState(it, shown = null) }

@FormFactorPreviews
@Composable
internal fun AdvancedScoresPreview() = EditEntryPreview(
    PreviewEntry.copy(score = ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 7.8, PreviewSections)),
)

@FormFactorPreviews
@Composable
internal fun AdvancedScoresOutOf100Preview() = EditEntryPreview(
    PreviewEntry.copy(
        score = ScoreState(
            format = ScoreFormat.POINT_100,
            shown = 78.0,
            sections = PreviewSections.map { it.copy(value = it.value * 10) }.toImmutableList(),
        ),
    ),
)

/** AniList's own five sections, the last without a score. */
private val PreviewSections = persistentListOf(
    SectionScore("Story", 8.0),
    SectionScore("Characters", 7.0),
    SectionScore("Visuals", 9.2),
    SectionScore("Audio", 7.0),
    SectionScore("Enjoyment", 0.0),
)

@Composable
private fun ScoreRowsPreview(state: (ScoreFormat) -> ScoreState) {
    ModalSheetPreviewFrame {
        Column(
            modifier = Modifier.padding(vertical = AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            for (format in ScoreFormat.entries) ScoreRow(state(format), onPick = {}, onPickSection = { _, _ -> })
        }
    }
}
