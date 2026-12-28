// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.BannerButton
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.TonalChip
import dev.vlamikx.anikanso.core.ui.description.DescriptionText
import dev.vlamikx.anikanso.core.ui.description.hasDescriptionText
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_less_synopsis
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_whole_synopsis
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.trailer_on_site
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
    val description = remember(top.description) { top.description?.takeIf(::hasDescriptionText) }
    val genres = page.media.genres
    val trailer = top.trailer
    if (description == null && genres.isEmpty() && trailer == null) return
    SectionCard(modifier, isExpanded = page.unfolded.synopsis) {
        // First, where they stay when the text gets longer.
        if (genres.isNotEmpty()) {
            ChipStrip {
                genres.forEach { genre -> TonalChip(genre, onClick = { onEvent(MediaEvent.GenreClicked(genre)) }) }
            }
        }
        if (description != null) Synopsis(description, page.unfolded, onEvent)
        if (trailer != null) TrailerPicture(page, trailer, onClick = { onEvent(MediaEvent.LinkClicked(trailer.url)) })
    }
}

@Composable
private fun Synopsis(html: String, unfolded: Unfolded, onEvent: (MediaEvent) -> Unit) {
    val isWhole = unfolded.synopsis
    var isLonger by remember(html) { mutableStateOf(false) }
    val unfold by rememberUpdatedState { onEvent(MediaEvent.SynopsisToggled) }
    Column {
        DescriptionText(
            html = html,
            revealedSpoilers = unfolded.spoilers,
            onRevealSpoiler = { onEvent(MediaEvent.SpoilerClicked(it)) },
            onOpenLink = { onEvent(MediaEvent.LinkClicked(it)) },
            // A tap only unfolds it: one on a text that someone reads would lose their place.
            modifier = if (isLonger && !isWhole) Modifier.pointerInput(Unit) { detectTap { unfold() } } else Modifier,
            maxLines = if (isWhole) Int.MAX_VALUE else SHORT_LINES,
            // The whole text never says that it is longer.
            onTextLayout = { if (!isWhole) isLonger = it.hasVisualOverflow },
        )
        if (isWhole || isLonger) {
            ExpandButton(
                label = stringResource(
                    if (isWhole) Res.string.show_less_synopsis else Res.string.show_whole_synopsis,
                ),
                isExpanded = isWhole,
                onToggle = { onEvent(MediaEvent.SynopsisToggled) },
                showsLabel = false,
            )
        } else {
            // The arrow has room around it, which the trailer needs without one, too.
            Spacer(Modifier.height(AniKansoTheme.spacing.small))
        }
    }
}

/** Leaves every touch to the text as well, whose long press selects a word. A link or a spoiler keeps its own taps. */
private suspend fun PointerInputScope.detectTap(onTap: () -> Unit) = awaitEachGesture {
    awaitFirstDown()
    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
    if (up != null) onTap()
}

/** The still of the trailer, which plays on its own site. */
@Composable
private fun TrailerPicture(page: MediaState.Page, trailer: Trailer, onClick: () -> Unit) {
    val name = stringResource(Res.string.watch_trailer, trailer.site)
    val shape = MaterialTheme.shapes.medium
    Box(
        modifier = Modifier
            .widthIn(max = MaxActionWidth)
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
        Text(
            text = stringResource(Res.string.trailer_on_site, trailer.site),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(AniKansoTheme.spacing.small)
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = CAPTION_ALPHA), MaterialTheme.shapes.small)
                .padding(horizontal = AniKansoTheme.spacing.small, vertical = AniKansoTheme.spacing.extraSmall)
                .clearAndSetSemantics {},
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** How many lines the synopsis has until someone wants all of it. */
private const val SHORT_LINES = 5

/** Dark enough for white text on a white picture. */
private const val CAPTION_ALPHA = 0.65f

private const val TRAILER_RATIO = 16f / 9f

/** Beyond this, the trailer's picture would be blurry. The buttons of the [EntryCard] get as wide, to line up with it. */
internal val MaxActionWidth = 480.dp
private val PlaySize = 32.dp
