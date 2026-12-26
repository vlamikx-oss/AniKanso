// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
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
import dev.vlamikx.anikanso.core.designsystem.component.PictureViewer
import dev.vlamikx.anikanso.core.designsystem.component.StatusBarTint
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.ui.media.cover
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.banner_of
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.cover_of
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.open_on_anilist
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_banner
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.show_cover
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.view_banner
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.view_cover
import org.jetbrains.compose.resources.stringResource

/**
 * The banner, the cover over its lower edge, and the title with what it is. A tap on a picture opens it whole, or shows
 * both sharp while they are blurred. One on the title opens its page on AniList. [bar] learns where the banner and the
 * title are.
 */
@Composable
internal fun MediaHero(
    page: MediaState.Page,
    bar: UnderBar,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val blurred = page.media.isAdult && LocalBlurAdultCovers.current && !page.revealed
    val onPicture = { picture: Picture ->
        onEvent(if (blurred) MediaEvent.BlurredClicked else MediaEvent.PictureClicked(picture))
    }
    // Beside large text, the cover would leave the title too little room for a word.
    val titleBelow = LocalDensity.current.fontScale >= LARGE_TEXT
    val spacing = AniKansoTheme.spacing
    Box(modifier.fillMaxWidth()) {
        Banner(page, blurred, onClick = { onPicture(Picture.Banner) }, Modifier.onBottom { bar.bannerBottom = it })
        Column(
            modifier = Modifier.padding(start = spacing.medium, top = BannerHeight - Overlap, end = spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
                Cover(page, blurred, onClick = { onPicture(Picture.Cover) })
                if (!titleBelow) {
                    TitleAndFacts(
                        page,
                        bar,
                        onEvent,
                        Modifier.padding(top = Overlap).heightIn(
                            min =
                            CoverHeight - Overlap,
                        ),
                    )
                }
            }
            if (titleBelow) TitleAndFacts(page, bar, onEvent)
        }
    }
}

/** The banner, which fades into the page, or the colour of the cover without one. */
@Composable
private fun Banner(page: MediaState.Page, isBlurred: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val banner = page.banner()
    val button = if (banner.exists) {
        Modifier.opensPicture(
            stringResource(if (isBlurred) Res.string.show_banner else Res.string.view_banner),
            onClick,
        )
    } else {
        Modifier
    }
    Box(modifier.testTag(TestTags.BANNER).fillMaxWidth().height(BannerHeight).then(button)) {
        CoverImage(
            image = banner,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
            revealed = page.revealed,
        )
        if (banner.exists) BannerFade() else BannerFade(start = 0f)
        StatusBarTint()
    }
}

@Composable
private fun Cover(page: MediaState.Page, isBlurred: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner)
    val cover = page.media.cover()
    val button = if (cover.exists) {
        Modifier.opensPicture(stringResource(if (isBlurred) Res.string.show_cover else Res.string.view_cover), onClick)
    } else {
        Modifier
    }
    CoverImage(
        image = cover,
        contentDescription = null,
        modifier = Modifier.testTag(TestTags.COVER).size(CoverWidth, CoverHeight).clip(shape).then(button),
        shape = shape,
        revealed = page.revealed,
    )
}

private fun Modifier.opensPicture(name: String, onClick: () -> Unit): Modifier = pointerHoverIcon(PointerIcon.Hand)
    .clickable(role = Role.Button, onClick = onClick)
    .semantics { contentDescription = name }

@Composable
private fun TitleAndFacts(
    page: MediaState.Page,
    bar: UnderBar,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall, Alignment.Bottom),
    ) {
        Title(
            page = page,
            onClick = { onEvent(MediaEvent.OpenOnAniListClicked) },
            modifier = Modifier.onBottom { bar.titleBottom = it },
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

/** The icon says that a tap leaves the app. */
@Composable
private fun Title(page: MediaState.Page, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                onClickLabel = stringResource(Res.string.open_on_anilist),
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = LocalMinimumInteractiveComponentSize.current),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = page.media.title.shownIn(page.titleLanguage),
            modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Icon(
            AppIcons.OpenInBrowser.painter(),
            contentDescription = null,
            modifier = Modifier.size(TitleIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The picture that someone opened, over the page, as long as there is one. */
@Composable
internal fun OpenedPicture(page: MediaState.Page, onClose: () -> Unit) {
    val title = page.media.title.shownIn(page.titleLanguage)
    when (page.unfolded.picture) {
        Picture.Cover -> PictureViewer(page.media.cover(), stringResource(Res.string.cover_of, title), onClose)
        Picture.Banner -> PictureViewer(page.banner(), stringResource(Res.string.banner_of, title), onClose)
        null -> Unit
    }
}

@Composable
@ReadOnlyComposable
private fun MediaState.Page.banner(): StoredImage = StoredImage.banner(
    url = (top as? TopContent.Loaded)?.top?.bannerImage,
    color = MaterialTheme.colorScheme.primaryContainer,
    isAdult = media.isAdult,
)

private val TitleIconSize = 18.dp
private val BannerHeight = 210.dp
private val CoverWidth = 118.dp
private val CoverHeight = 172.dp

/** How much of the cover is on the banner. */
private val Overlap = 67.dp

/** The font scale from which the title goes below the cover. */
private const val LARGE_TEXT = 1.5f
