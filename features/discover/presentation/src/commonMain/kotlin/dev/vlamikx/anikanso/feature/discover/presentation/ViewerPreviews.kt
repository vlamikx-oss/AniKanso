// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItems
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.discover.domain.LibraryFilter
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap

// What only a Viewer sees of Discover. The previews beside each screen are a Guest's.

@FormFactorPreviews
@Composable
internal fun DiscoverViewerPreview() {
    DiscoverPreview(RowContent.Loaded(PreviewMedia, TitleLanguage.ROMAJI), library = PreviewLibrary)
}

@FormFactorPreviews
@Composable
internal fun ChartStandardViewerPreview() {
    ChartPreview(Chart.TOP_100_ANIME, ListLayout.Standard, library = PreviewLibrary)
}

@FormFactorPreviews
@Composable
internal fun ChartCompactViewerPreview() {
    ChartPreview(Chart.TOP_100_ANIME, ListLayout.Compact, library = PreviewLibrary)
}

/** Only the titles of the Library. */
@FormFactorPreviews
@Composable
internal fun SearchViewerPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "",
        PreviewMedia.filter { it.id in PreviewLibrary.statuses }
            .mapIndexed { index, media -> SearchResult.Media(index, media) },
        filters = SearchFilters(library = LibraryFilter.ONLY),
        library = PreviewLibrary,
    )
}

/**
 * The menu of a title outside the Library and of one in it, on a menu's surface: a preview can't draw a menu that is
 * open. Under them is each state of the filter, whose place is at the end of its row, which a phone shows only after
 * scrolling.
 */
@FormFactorPreviews
@Composable
internal fun ViewerMenusPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                for (statuses in listOf(persistentMapOf(), PreviewLibrary.statuses)) {
                    Surface(
                        shape = MenuDefaults.shape,
                        color = MenuDefaults.containerColor,
                        shadowElevation = MenuDefaults.ShadowElevation,
                    ) {
                        ContextMenuItems(
                            mediaMenu(PreviewMedia.first(), TitleLanguage.ROMAJI, ViewerLibrary(statuses)) {},
                            Modifier.width(IntrinsicSize.Max),
                        )
                    }
                }
                WrappingRow {
                    for (filter in listOf(null) + LibraryFilter.entries) {
                        LibraryFilterChip(filter, onPick = {})
                    }
                }
            }
        }
    }
}

/** Every status, and a title without one after them. */
private val PreviewLibrary = ViewerLibrary(
    listOf(
        MediaListStatus.CURRENT,
        MediaListStatus.REPEATING,
        MediaListStatus.COMPLETED,
        MediaListStatus.PLANNING,
        MediaListStatus.PAUSED,
        MediaListStatus.DROPPED,
    ).withIndex().associate { (index, status) -> PreviewMedia[index].id to status }.toImmutableMap(),
)
