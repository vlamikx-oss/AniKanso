// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection

/**
 * A screen with [topBar] above its [content], like Material's `Scaffold`, but with Tab reaching the top bar first.
 *
 * Tab moves the focus in the order elements are placed, and `Scaffold` places its top bar last, so that it draws
 * over the content. A keyboard user would reach the content before the back arrow above it. This one lays the two out
 * one above the other, so Tab follows the reading order. [content] gets the padding that keeps it clear of the system
 * bars, apart from the top one, which [topBar] handles. [snackbarHost] draws over its bottom.
 */
@Composable
fun ScreenScaffold(
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (contentPadding: PaddingValues) -> Unit,
) {
    Scaffold(modifier = modifier, snackbarHost = snackbarHost) { insetsPadding ->
        val layoutDirection = LocalLayoutDirection.current
        val contentPadding = PaddingValues(
            start = insetsPadding.calculateStartPadding(layoutDirection),
            end = insetsPadding.calculateEndPadding(layoutDirection),
            bottom = insetsPadding.calculateBottomPadding(),
        )
        Column {
            topBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content(contentPadding) }
        }
    }
}
