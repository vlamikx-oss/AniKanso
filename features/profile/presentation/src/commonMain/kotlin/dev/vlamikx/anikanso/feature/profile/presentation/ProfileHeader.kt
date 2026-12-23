// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.more_options
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.open_on_anilist
import org.jetbrains.compose.resources.stringResource

/** The [viewer]'s banner with the buttons on it, their avatar over its edge, and their name. */
@Composable
internal fun ProfileHeader(viewer: ProfileViewer?, onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    // How much of the avatar is on the banner.
    val overlap = AniKansoTheme.spacing.extraLarge
    Box(modifier.fillMaxWidth()) {
        Banner(viewer?.bannerImage)
        // Before the name in the reading order, as in a top bar.
        HeaderButtons(
            hasPage = viewer?.siteUrl != null,
            onEvent = onEvent,
            modifier = Modifier.align(Alignment.TopEnd),
        )
        Row(
            modifier = Modifier.padding(start = AniKansoTheme.spacing.medium, end = AniKansoTheme.spacing.medium)
                .padding(top = BannerHeight - overlap),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            Avatar(viewer)
            Box(
                modifier = Modifier.padding(top = overlap).heightIn(min = AvatarSize - overlap),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (viewer == null) {
                    Placeholder(Modifier.size(width = 160.dp, height = 20.dp))
                } else {
                    Text(
                        text = viewer.name,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
        }
    }
}

/** The banner, which fades into the page, or a tonal surface without one. */
@Composable
private fun Banner(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(BannerHeight)) {
        CoverImage(
            image = StoredImage.banner(url, color = null, isAdult = false),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
        )
        if (url != null) {
            val page = MaterialTheme.colorScheme.background
            Box(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(FADE_START to Color.Transparent, 1f to page)),
            )
            StatusBarTint(page)
        }
    }
}

/**
 * The [page]'s colour over the banner behind the status bar. The system's icons contrast with the page, and a banner can
 * be as bright or as dark as they are.
 */
@Composable
private fun StatusBarTint(page: Color) {
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        Modifier.fillMaxWidth().height(statusBar * TINT_REACH).background(
            Brush.verticalGradient(
                0f to page.copy(alpha = TINT_ALPHA),
                1f / TINT_REACH to page.copy(alpha = TINT_ALPHA),
                1f to page.copy(alpha = 0f),
            ),
        ),
    )
}

/** The avatar, or the first letter of the name for someone without one. */
@Composable
private fun Avatar(viewer: ProfileViewer?) {
    val colors = MaterialTheme.colorScheme
    val ring = Modifier.size(AvatarSize).border(AvatarRing, colors.background, CircleShape).padding(AvatarRing)
    if (viewer != null && viewer.avatarMedium == null && viewer.avatarLarge == null) {
        Surface(ring.clearAndSetSemantics {}, shape = CircleShape, color = colors.tertiaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(viewer.name.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge)
            }
        }
    } else {
        CoverImage(
            image = StoredImage.portrait(viewer?.avatarMedium, viewer?.avatarLarge),
            contentDescription = null,
            modifier = ring,
            shape = CircleShape,
        )
    }
}

/** The gear, and the overflow when the Viewer [has a page][hasPage] to open. */
@Composable
private fun HeaderButtons(hasPage: Boolean, onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.windowInsetsPadding(WindowInsets.statusBars).padding(AniKansoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        OnBanner { SettingsButton(onClick = { onEvent(ProfileEvent.SettingsClicked) }) }
        if (hasPage) OnBanner { Overflow(onOpenPage = { onEvent(ProfileEvent.OpenOnAniListClicked) }) }
    }
}

/** A dark disc under a button, so that its icon shows on any banner. */
@Composable
private fun OnBanner(button: @Composable () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.scrim.copy(alpha = DISC_ALPHA),
        contentColor = Color.White,
        content = button,
    )
}

@Composable
private fun Overflow(onOpenPage: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ControlHint(stringResource(Res.string.more_options)) { label ->
            IconButton(onClick = { open = true }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(AppIcons.More.painter(), contentDescription = null, tint = LocalContentColor.current)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.open_on_anilist)) },
                onClick = {
                    open = false
                    onOpenPage()
                },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                leadingIcon = { Icon(AppIcons.OpenInBrowser.painter(), contentDescription = null) },
            )
        }
    }
}

private val BannerHeight = 168.dp
private val AvatarSize = 96.dp
private val AvatarRing = 3.dp

/** From where down the banner fades. */
private const val FADE_START = 0.6f

/** Strong enough for the status bar's icons on a banner of their own colour. */
private const val TINT_ALPHA = 0.65f

/** How far the tint fades out, in heights of the status bar. */
private const val TINT_REACH = 1.6f

/** Dark enough for a white icon on a white banner. */
private const val DISC_ALPHA = 0.55f
