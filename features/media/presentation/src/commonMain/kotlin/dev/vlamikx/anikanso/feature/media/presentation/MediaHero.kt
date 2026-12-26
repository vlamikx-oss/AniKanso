// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.BannerFade
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.LocalBlurAdultCovers
import dev.vlamikx.anikanso.core.designsystem.component.StatusBarTint
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.ui.media.cover
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_cover
import org.jetbrains.compose.resources.stringResource

/**
 * The banner, the cover over its lower edge, and the title with what it is. A tap on a blurred picture calls [onReveal],
 * which shows both
 * sharp. [bar] learns where the banner and the title are.
 */
@Composable
internal fun MediaHero(page: MediaState.Page, bar: UnderBar, onReveal: () -> Unit, modifier: Modifier = Modifier) {
    val blurred = page.media.isAdult && LocalBlurAdultCovers.current && !page.revealed
    val reveal = onReveal.takeIf { blurred }
    // Beside large text, the cover would leave the title too little room for a word.
    val titleBelow = LocalDensity.current.fontScale >= LARGE_TEXT
    val spacing = AniKansoTheme.spacing
    Box(modifier.fillMaxWidth()) {
        Banner(page, reveal, Modifier.onBottom { bar.bannerBottom = it })
        Column(
            modifier = Modifier.padding(start = spacing.medium, top = BannerHeight - Overlap, end = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
                Cover(page, reveal)
                if (!titleBelow) {
                    TitleAndFacts(page, bar, Modifier.padding(top = Overlap).heightIn(min = CoverHeight - Overlap))
                }
            }
            if (titleBelow) TitleAndFacts(page, bar)
        }
    }
}

/** The banner, which fades into the page, or the colour of the cover without one. */
@Composable
private fun Banner(page: MediaState.Page, onReveal: (() -> Unit)?, modifier: Modifier = Modifier) {
    val url = (page.top as? TopContent.Loaded)?.top?.bannerImage
    // For a finger and a mouse. The cover does the same, and is there for the keyboard and a screen reader.
    val tap = if (onReveal == null) Modifier else Modifier.pointerInput(onReveal) { detectTapGestures { onReveal() } }
    Box(modifier.testTag(TestTags.BANNER).fillMaxWidth().height(BannerHeight).then(tap)) {
        CoverImage(
            image = StoredImage.banner(url, MaterialTheme.colorScheme.primaryContainer, page.media.isAdult),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            revealed = page.revealed,
        )
        if (url == null) BannerFade(start = 0f) else BannerFade()
        StatusBarTint()
    }
}

@Composable
private fun Cover(page: MediaState.Page, onReveal: (() -> Unit)?) {
    val shape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner)
    val showCover = stringResource(Res.string.show_cover)
    val button = if (onReveal == null) {
        Modifier
    } else {
        Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button, onClick = onReveal)
            .semantics { contentDescription = showCover }
    }
    CoverImage(
        image = page.media.cover(),
        contentDescription = null,
        modifier = Modifier.testTag(TestTags.COVER).size(CoverWidth, CoverHeight).clip(shape).then(button),
        shape = shape,
        revealed = page.revealed,
    )
}

@Composable
private fun TitleAndFacts(page: MediaState.Page, bar: UnderBar, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall, Alignment.Bottom),
    ) {
        Text(
            text = page.media.title.shownIn(page.titleLanguage),
            modifier = Modifier.onBottom { bar.titleBottom = it }.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        val facts = page.media.facts(duration = (page.top as? TopContent.Loaded)?.top?.duration)
        if (facts.isNotEmpty()) {
            Text(
                text = facts,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private val BannerHeight = 210.dp
private val CoverWidth = 118.dp
private val CoverHeight = 172.dp

/** How much of the cover is on the banner. */
private val Overlap = 67.dp

/** The font scale from which the title goes below the cover. */
private const val LARGE_TEXT = 1.5f
