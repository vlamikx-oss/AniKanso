// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.see_all
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.SeeAllTile
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_popular
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_popular_manhwa
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_popular_this_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_top_100
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_trending
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.row_upcoming_next_season
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * What a row of the landing can do: fetch its list again, open the whole list from the header and from the last tile,
 * open the title with an id, and what is picked in the menu of one.
 */
@Immutable
internal class LandingRowActions(
    val onRetry: () -> Unit,
    val onSeeAll: () -> Unit,
    val onOpenMedia: (Int) -> Unit,
    val onMenu: (MediaMenuEvent) -> Unit,
)

/**
 * A row of the landing: its title, and the posters, the placeholders or the failure of its list. A Viewer sees the
 * status of each title in their [library].
 */
@Composable
internal fun LandingRowItem(
    shown: ShownRow,
    library: ViewerLibrary?,
    actions: LandingRowActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Header(stringResource(shown.row.title), actions.onSeeAll)
        Swapping(shown.content) { content ->
            when (content) {
                RowContent.Loading -> LoadingPosters()

                is RowContent.Failed -> LoadFailureMessage(
                    content.failure,
                    actions.onRetry,
                    Modifier.heightIn(min = MessageHeight),
                )

                is RowContent.Loaded -> Posters(content, library, actions)
            }
        }
    }
}

@Composable
private fun Header(title: String, onSeeAll: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(
            onClick = onSeeAll,
            modifier = Modifier.testTag(TestTags.SEE_ALL).pointerHoverIcon(PointerIcon.Hand),
        ) {
            Text(stringResource(SharedRes.string.see_all))
        }
    }
}

@Composable
private fun Posters(titles: RowContent.Loaded, library: ViewerLibrary?, actions: LandingRowActions) {
    LazyRow(
        modifier = Modifier.testTag(TestTags.ROW),
        contentPadding = RowPadding,
        horizontalArrangement = Arrangement.spacedBy(PosterGap),
    ) {
        items(titles.media) { media ->
            MediaPoster(
                media = media,
                titleLanguage = titles.titleLanguage,
                modifier = Modifier.testTag(TestTags.CHART_CARD),
                status = library?.statuses?.get(media.id),
                contextMenu = mediaMenu(media, titles.titleLanguage, library, actions.onMenu),
                longPress = editEntry(media, library, actions.onMenu),
                onClick = { actions.onOpenMedia(media.id) },
            )
        }
        item { SeeAllTile(actions.onSeeAll) }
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

private val LandingRow.title: StringResource
    get() = when (this) {
        LandingRow.TRENDING_ANIME, LandingRow.TRENDING_MANGA -> Res.string.row_trending
        LandingRow.POPULAR_THIS_SEASON -> Res.string.row_popular_this_season
        LandingRow.UPCOMING_NEXT_SEASON -> Res.string.row_upcoming_next_season
        LandingRow.POPULAR_ANIME, LandingRow.POPULAR_MANGA -> Res.string.row_popular
        LandingRow.POPULAR_MANHWA -> Res.string.row_popular_manhwa
        LandingRow.TOP_100_ANIME, LandingRow.TOP_100_MANGA -> Res.string.row_top_100
    }

private val RowPadding: PaddingValues
    @Composable @ReadOnlyComposable
    get() = PaddingValues(horizontal = AniKansoTheme.spacing.medium)

private val PosterGap = 12.dp

/** As tall as a cover, so little moves when a message takes the place of the posters. */
private val MessageHeight = 192.dp

/** More than fit in any window. */
private const val PLACEHOLDERS = 30
