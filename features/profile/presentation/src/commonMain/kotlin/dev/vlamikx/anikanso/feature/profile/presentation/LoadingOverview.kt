// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown

/** Placeholders for the tiles and the first charts, or the time left while AniList asks the app to wait. */
@Composable
internal fun LoadingOverview() {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage()
        return
    }
    Column(
        // A screen reader hears that something is loading, once.
        modifier = Modifier.clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
    ) {
        WrappingRow(spacing = AniKansoTheme.spacing.small) {
            repeat(TILES) { Placeholder(Modifier.size(width = 72.dp, height = 40.dp), MaterialTheme.shapes.medium) }
        }
        InColumns(List(CHARTS) { it }) {
            CardSurface {
                Placeholder(Modifier.size(width = 64.dp, height = 16.dp))
                Placeholder(Modifier.fillMaxWidth().height(144.dp), MaterialTheme.shapes.medium)
            }
        }
    }
}

private const val TILES = 5
private const val CHARTS = 4
