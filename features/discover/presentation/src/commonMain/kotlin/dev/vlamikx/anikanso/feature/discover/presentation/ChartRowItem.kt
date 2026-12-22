// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_trending
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A row of the landing: its title, and the posters, the placeholders or the failure of its Chart. */
@Composable
internal fun ChartRowItem(row: ChartRow, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Text(
            text = stringResource(row.chart.rowTitle),
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        when (val content = row.content) {
            RowContent.Loading -> LoadingPosters()
            is RowContent.Failed -> LoadFailureMessage(content.failure, onRetry, Modifier.heightIn(min = MessageHeight))
            is RowContent.Loaded -> Posters(content.media, content.titleLanguage)
        }
    }
}

@Composable
private fun Posters(media: ImmutableList<MediaCard>, titleLanguage: TitleLanguage) {
    LazyRow(contentPadding = RowPadding, horizontalArrangement = Arrangement.spacedBy(PosterGap)) {
        items(media, key = { it.id }) {
            MediaPoster(it, titleLanguage, modifier = Modifier.testTag(TestTags.CHART_CARD))
        }
    }
}

/** Placeholders, or the time left while AniList asks the app to wait. */
@Composable
private fun LoadingPosters() {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage(Modifier.heightIn(min = MessageHeight))
    } else {
        LazyRow(
            // A screen reader hears that something is loading, once.
            modifier = Modifier.clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            contentPadding = RowPadding,
            horizontalArrangement = Arrangement.spacedBy(PosterGap),
            userScrollEnabled = false,
        ) {
            items(PLACEHOLDERS) { MediaPosterPlaceholder() }
        }
    }
}

private val Chart.rowTitle: StringResource
    get() = when (this) {
        Chart.TRENDING_ANIME -> Res.string.row_trending
    }

private val RowPadding: PaddingValues
    @Composable @ReadOnlyComposable
    get() = PaddingValues(horizontal = AniKansoTheme.spacing.medium)

private val PosterGap = 12.dp

/** As tall as a cover, so little moves when a message takes the place of the posters. */
private val MessageHeight = 192.dp

/** More than fit in any window. */
private const val PLACEHOLDERS = 30
