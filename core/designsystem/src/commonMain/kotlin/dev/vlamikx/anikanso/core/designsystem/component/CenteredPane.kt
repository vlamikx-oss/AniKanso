// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * Centres [content] in a wide window at no more than [maxWidth], and gives it the whole width of a narrower one. For a
 * screen that reads as one column, whose lines would get too long.
 *
 * Put it inside what scrolls, not around it, so the wheel also scrolls with the mouse beside the content.
 */
@Composable
fun CenteredPane(
    modifier: Modifier = Modifier,
    maxWidth: Dp = AniKansoTheme.sizes.maxContentWidth,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) { content() }
    }
}

@FormFactorPreviews
@Composable
internal fun CenteredPanePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane {
                Column(
                    modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                    verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                ) {
                    Text(PREVIEW_SCREEN, style = MaterialTheme.typography.headlineSmall)
                    PreviewNotifications.forEach { notification ->
                        Card(Modifier.fillMaxWidth()) {
                            Text(notification, Modifier.padding(AniKansoTheme.spacing.medium))
                        }
                    }
                }
            }
        }
    }
}

private const val PREVIEW_SCREEN = "Inbox"
private val PreviewNotifications = listOf("Episode 5 aired", "Episode 12 aired", "A new season was added")
