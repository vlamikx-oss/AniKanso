// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.vlamikx.anikanso.core.designsystem.component.BannerButton
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.copy_link
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.more_options
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.open_on_anilist
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.share
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Where the bar and what scrolls under it are, from the top of the window. The bar lies on the banner at first, and
 * takes over from the banner and from the title as each goes under it.
 */
@Stable
internal class UnderBar(val scroll: ScrollState) {
    var barBottom by mutableFloatStateOf(0f)
    var bannerBottom by mutableFloatStateOf(Float.POSITIVE_INFINITY)
    var titleBottom by mutableFloatStateOf(Float.POSITIVE_INFINITY)

    val isOnBanner by derivedStateOf { bannerBottom > barBottom }
    val showsTitle by derivedStateOf { titleBottom <= barBottom }
}

/** Reports where the lower edge of this is, on every layout and scroll. */
internal fun Modifier.onBottom(report: (Float) -> Unit): Modifier =
    onGloballyPositioned { report(it.positionInRoot().y + it.size.height) }

/**
 * The way back and the overflow, over a page that begins with a banner. Below the banner it is a bar like any other, with
 * the [title] once that has scrolled away, and a tap on it goes back to the top. Put it before the page: it comes first
 * for the keyboard and for a screen reader then, as a top bar does, although it lies on top.
 */
@Composable
internal fun BannerBar(
    title: String,
    page: UnderBar,
    onEvent: (MediaEvent) -> Unit,
    canShare: Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val color by animateColorAsState(if (page.isOnBanner) surface.copy(alpha = 0f) else surface)
    // On the banner, what is between the buttons belongs to the banner.
    val toTop = if (page.isOnBanner) {
        Modifier
    } else {
        Modifier.pointerInput(page) { detectTapGestures { scope.launch { page.scroll.animateScrollTo(0) } } }
    }
    CenteredPane(
        modifier
            .zIndex(1f)
            .semantics {
                isTraversalGroup = true
                traversalIndex = -1f
            }
            .onBottom { page.barBottom = it }
            .drawBehind { drawRect(color) }
            .then(toTop),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(BarHeight)
                .padding(horizontal = AniKansoTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BannerButton(isOnBanner = page.isOnBanner) { BackButton(onClick = { onEvent(MediaEvent.BackClicked) }) }
            Box(Modifier.weight(1f)) { BarTitle(title, isVisible = page.showsTitle) }
            BannerButton(isOnBanner = page.isOnBanner) { Overflow(onEvent, canShare) }
        }
    }
}

/** For the eye only: a screen reader has the title on the page. */
@Composable
private fun BarTitle(title: String, isVisible: Boolean) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
    ) {
        Text(
            text = title,
            modifier = Modifier.clearAndSetSemantics {},
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun Overflow(onEvent: (MediaEvent) -> Unit, canShare: Boolean) {
    var open by remember { mutableStateOf(false) }

    @Composable
    fun Choice(icon: AppIcons, label: String, event: MediaEvent) {
        DropdownMenuItem(
            text = { Text(label) },
            onClick = {
                open = false
                onEvent(event)
            },
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            leadingIcon = { Icon(icon.painter(), contentDescription = null) },
        )
    }

    Box {
        ControlHint(stringResource(Res.string.more_options)) { label ->
            IconButton(onClick = { open = true }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(AppIcons.More.painter(), contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Choice(AppIcons.OpenInBrowser, stringResource(Res.string.open_on_anilist), MediaEvent.OpenOnAniListClicked)
            if (canShare) {
                Choice(AppIcons.Share, stringResource(Res.string.share), MediaEvent.ShareClicked)
            } else {
                Choice(AppIcons.Copy, stringResource(Res.string.copy_link), MediaEvent.ShareClicked)
            }
        }
    }
}

/** The height of the bar, below the status bar. */
internal val BarHeight = 64.dp

/** Further down the page, where the bar has the title. */
@FormFactorPreviews
@Composable
internal fun BannerBarPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Box {
                val scroll = rememberScrollState()
                val page = remember(scroll) {
                    UnderBar(scroll).apply {
                        bannerBottom = -1f
                        titleBottom = -1f
                    }
                }
                BannerBar("The Lantern Post Office at the End of the Pier", page, onEvent = {}, canShare = true)
            }
        }
    }
}
