// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.BannerButton
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.description.DescriptionText
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.less
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.more
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.watch_trailer
import org.jetbrains.compose.resources.stringResource

/** What the title is about, its genres and its trailer, or nothing where AniList has none of them. */
@Composable
internal fun SynopsisCard(
    page: MediaState.Page,
    top: MediaTop,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = top.description?.takeIf { it.isNotBlank() }
    val genres = page.media.genres
    val trailer = top.trailer
    if (description == null && genres.isEmpty() && trailer == null) return
    SectionCard(modifier) {
        if (description != null) Synopsis(description, page.unfolded, onEvent)
        if (genres.isNotEmpty()) {
            ChipLines {
                genres.forEach { genre -> TonalChip(genre, onClick = { onEvent(MediaEvent.GenreClicked(genre)) }) }
            }
        }
        if (trailer != null) TrailerPicture(page, trailer, onClick = { onEvent(MediaEvent.LinkClicked(trailer.url)) })
    }
}

@Composable
private fun Synopsis(html: String, unfolded: Unfolded, onEvent: (MediaEvent) -> Unit) {
    val isWhole = unfolded.synopsis
    var isLonger by remember(html) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        DescriptionText(
            html = html,
            revealedSpoilers = unfolded.spoilers,
            onRevealSpoiler = { onEvent(MediaEvent.SpoilerClicked(it)) },
            onOpenLink = { onEvent(MediaEvent.LinkClicked(it)) },
            modifier = Modifier.testTag(TestTags.SYNOPSIS),
            maxLines = if (isWhole) Int.MAX_VALUE else SHORT_LINES,
            // The whole text never says that it is longer.
            onTextLayout = { if (!isWhole) isLonger = it.hasVisualOverflow },
        )
        if (isWhole || isLonger) {
            Text(
                text = stringResource(if (isWhole) Res.string.less else Res.string.more),
                modifier = Modifier
                    .clip(MaterialTheme.shapes.extraSmall)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(role = Role.Button) { onEvent(MediaEvent.SynopsisToggled) }
                    .padding(vertical = AniKansoTheme.spacing.extraSmall),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** The still of the trailer, which plays on its own site. */
@Composable
private fun TrailerPicture(page: MediaState.Page, trailer: Trailer, onClick: () -> Unit) {
    val name = stringResource(Res.string.watch_trailer)
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .widthIn(max = MaxTrailerWidth)
            .fillMaxWidth()
            .aspectRatio(TRAILER_RATIO)
            .clip(shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        CoverImage(
            image = StoredImage.trailer(
                trailer.thumbnail,
                MaterialTheme.colorScheme.primaryContainer,
                page.media.isAdult,
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = shape,
            revealed = page.revealed,
        )
        BannerButton {
            Icon(
                AppIcons.Play.painter(filled = true),
                contentDescription = null,
                modifier = Modifier.padding(AniKansoTheme.spacing.medium).size(PlaySize),
            )
        }
    }
}

/** How many lines the synopsis has until someone wants all of it. */
private const val SHORT_LINES = 5

private const val TRAILER_RATIO = 16f / 9f

/** Beyond this, the picture would fill a wide window, and be blurry in it. */
private val MaxTrailerWidth = 480.dp
private val PlaySize = 32.dp
