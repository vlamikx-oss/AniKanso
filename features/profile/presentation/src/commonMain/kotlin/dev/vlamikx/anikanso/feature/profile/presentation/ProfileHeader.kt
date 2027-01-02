// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.BannerButton
import dev.vlamikx.anikanso.core.designsystem.component.BannerFade
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StatusBarTint
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.more_options
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.open_on_anilist
import org.jetbrains.compose.resources.stringResource

/**
 * The [viewer]'s banner with the buttons on it, their avatar over its edge, and their name. In a wide window the banner
 * fills the width, and the avatar and the name stay in the middle, over the cards.
 */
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
        CenteredPane(Modifier.padding(top = BannerHeight - overlap)) {
            Row(
                modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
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
}

/** The banner, which fades into the page, or a tonal surface without one. */
@Composable
private fun Banner(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.testTag(TestTags.BANNER).fillMaxWidth().height(BannerHeight)) {
        CoverImage(
            image = StoredImage.banner(url, color = null, isAdult = false),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = RectangleShape,
        )
        if (url != null) {
            BannerFade()
            StatusBarTint()
        }
    }
}

/** The avatar, or the first letter of the name for someone without one. */
@Composable
private fun Avatar(viewer: ProfileViewer?) {
    val colors = MaterialTheme.colorScheme
    val ring = Modifier.testTag(TestTags.AVATAR)
        .size(AvatarSize)
        .border(AvatarRing, colors.background, CircleShape)
        .padding(AvatarRing)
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
        BannerButton { SettingsButton(onClick = { onEvent(ProfileEvent.SettingsClicked) }) }
        if (hasPage) BannerButton { Overflow(onOpenPage = { onEvent(ProfileEvent.OpenOnAniListClicked) }) }
    }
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
