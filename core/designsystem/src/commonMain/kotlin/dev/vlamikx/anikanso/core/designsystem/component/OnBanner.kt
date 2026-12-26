// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * A dark disc under an icon button on a banner, so that its icon shows on any picture. The disc goes away once the button
 * is no longer [on a banner][isOnBanner] but on a bar in the page's colours.
 */
@Composable
fun BannerButton(modifier: Modifier = Modifier, isOnBanner: Boolean = true, button: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val disc by animateColorAsState(
        colors.scrim.copy(alpha = if (isOnBanner) DISC_ALPHA else 0f),
        motion.defaultEffectsSpec(),
    )
    val icon by animateColorAsState(if (isOnBanner) Color.White else colors.onSurface, motion.defaultEffectsSpec())
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = disc,
        contentColor = icon,
        content = button,
    )
}

/** Fades the lower part of the banner it lies on into the page, from [start] of the banner's height down. */
@Composable
fun BannerFade(modifier: Modifier = Modifier, start: Float = FADE_START) {
    val page = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(start to Color.Transparent, 1f to page)))
}

/**
 * The page's colour over the banner behind the status bar. The system's icons contrast with the page, and a banner can
 * be as bright or as dark as they are.
 */
@Composable
fun StatusBarTint(modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.background
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier.fillMaxWidth().height(statusBar * TINT_REACH).background(
            Brush.verticalGradient(
                0f to page.copy(alpha = TINT_ALPHA),
                1f / TINT_REACH to page.copy(alpha = TINT_ALPHA),
                1f to page.copy(alpha = 0f),
            ),
        ),
    )
}

/** From where down a banner fades. */
private const val FADE_START = 0.6f

/** Strong enough for the status bar's icons on a banner of their own colour. */
private const val TINT_ALPHA = 0.65f

/** How far the tint fades out, in heights of the status bar. */
private const val TINT_REACH = 1.6f

/** Dark enough for a white icon on a white banner. */
private const val DISC_ALPHA = 0.55f

/** A white banner, on which the icons are hardest to see, with a button on each side. */
@FormFactorPreviews
@Composable
internal fun OnBannerPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Box {
                Box(Modifier.fillMaxWidth().height(168.dp).background(Color.White, RectangleShape)) {
                    BannerFade()
                    StatusBarTint()
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(AniKansoTheme.spacing.small),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for ((icon, name) in listOf(AppIcons.Back to "Back", AppIcons.More to "More options")) {
                        BannerButton {
                            ControlHint(name) { label ->
                                IconButton(onClick = {}, modifier = label) { Icon(icon.painter(), null) }
                            }
                        }
                    }
                }
            }
        }
    }
}
