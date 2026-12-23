// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.see_all
import org.jetbrains.compose.resources.stringResource

/** The last tile of a row of [MediaPoster]s that is only the start of a list: it opens all of it. */
@Composable
fun SeeAllTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.width(AniKansoTheme.sizes.posterWidth),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ClickableSurface(onClick, Modifier.fillMaxWidth().aspectRatio(COVER_RATIO)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(AniKansoTheme.spacing.small),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    painter = AppIcons.SeeAll.painter(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.see_all),
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** Beside a poster, whose cover it is as tall as. */
@FormFactorPreviews
@Composable
internal fun SeeAllTilePreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            WrappingRow(Modifier.padding(AniKansoTheme.spacing.medium)) {
                MediaPoster(PreviewItems.first().media, titleLanguage = null)
                SeeAllTile(onClick = {})
            }
        }
    }
}
