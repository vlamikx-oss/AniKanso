// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.ui.media.cover
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_title
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Opens the Favourites. It shows the covers of the [first] favourite anime, and is a row alone without any. */
@Composable
internal fun FavouritesCard(first: ImmutableList<MediaCard>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ClickableSurface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand).testTag(TestTags.OPEN_FAVOURITES),
        ) {
            Column {
                Row(
                    modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.favourites_title),
                        modifier = Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Icon(AppIcons.Next.painter(), contentDescription = null)
                }
                Appearing(first.ifEmpty { null }) { CoverStrip(it) }
            }
        }
    }
}

/** One line of covers. Those that have no room run off the card's end, which cuts them. */
@Composable
private fun CoverStrip(media: List<MediaCard>) {
    Row(
        modifier = Modifier
            .padding(start = AniKansoTheme.spacing.medium, bottom = AniKansoTheme.spacing.medium)
            .fillMaxWidth()
            .wrapContentWidth(Alignment.Start, unbounded = true),
        horizontalArrangement = Arrangement.spacedBy(StripGap),
    ) {
        media.forEach {
            CoverImage(it.cover(), contentDescription = null, Modifier.size(StripCoverWidth, StripCoverHeight))
        }
    }
}

/** As many as fill the card at its widest. */
internal const val STRIP_COVERS = 12

private val StripCoverWidth = 72.dp
private val StripCoverHeight = 104.dp
private val StripGap = 10.dp
