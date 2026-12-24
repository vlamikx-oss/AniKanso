// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.LoadMoreFailure
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown

/** A grid of [placeholder]s in place of a list that is loading, or the time left while AniList asks the app to wait. */
@Composable
internal fun LoadingGrid(contentPadding: PaddingValues, minColumnWidth: Dp, placeholder: @Composable () -> Unit) {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage()
    } else {
        AdaptiveGrid(
            // A screen reader hears that something is loading, once.
            modifier = Modifier.fillMaxSize()
                .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            minColumnWidth = minColumnWidth,
            contentPadding = contentPadding,
        ) {
            items(PLACEHOLDERS) { placeholder() }
        }
    }
}

/** Why a list has nothing to show. It is a list itself, so that it can be pulled down too. */
@Composable
internal fun FailedList(failure: LoadFailure, onRetry: () -> Unit, contentPadding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { LoadFailureMessage(failure, onRetry, Modifier.fillParentMaxSize()) }
    }
}

/** What the [end] of a list says about its next page, below its last item. */
internal fun LazyGridScope.listEnd(end: ListEnd, onRetry: () -> Unit) {
    when (end) {
        ListEnd.Nothing -> Unit

        ListEnd.LoadingMore -> item(span = { GridItemSpan(maxLineSpan) }) {
            LoadingMessage(Modifier.heightIn(min = 96.dp))
        }

        ListEnd.LoadMoreFailed -> item(span = { GridItemSpan(maxLineSpan) }) {
            LoadMoreFailure(onRetry = onRetry)
        }
    }
}

/** More than fit in most windows. */
private const val PLACEHOLDERS = 30
