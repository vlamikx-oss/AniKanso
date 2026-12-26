// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// The app's animations (ADR-0080). Their speeds are Material's own, from `MaterialTheme.motionScheme`: a "spatial" spec
// for what moves or changes its size, an "effects" one for colours and transparency.

/**
 * Shows [content] in a row while [visible]. It grows to its width as it fades in, so that its neighbours make room, and
 * goes the same way. Nothing is left of it then, no gap either.
 */
@Composable
fun RowScope.Appearing(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec()) + expandHorizontally(motion.defaultSpatialSpec()),
        exit = fadeOut(motion.defaultEffectsSpec()) + shrinkHorizontally(motion.defaultSpatialSpec()),
    ) { content() }
}

/** The same in a column, where it grows to its height. */
@Composable
fun ColumnScope.Appearing(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
        exit = fadeOut(motion.defaultEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec()),
    ) { content() }
}

/**
 * Fades from one [content] to another in the same place, such as from a placeholder to what has loaded, once the
 * [contentKey] of [state] changes. What only changes within one content is not animated. The size changes at once: a
 * page would otherwise be cut off while it grows, and lose its place.
 */
@Composable
fun <T> Swapping(state: T, contentKey: (T) -> Any?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = {
            fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) using null
        },
        contentKey = contentKey,
    ) { content(it) }
}

/** For what unfolds more of itself in place, such as a card: it grows and shrinks instead of jumping. */
fun Modifier.unfolding(motion: MotionScheme): Modifier = animateContentSize(motion.defaultSpatialSpec())

/** For an item of a lazy list with keys: it fades in and out, and slides to its new place. */
fun LazyItemScope.movingItem(motion: MotionScheme): Modifier = Modifier.animateItem(
    fadeInSpec = motion.defaultEffectsSpec(),
    placementSpec = motion.defaultSpatialSpec(),
    fadeOutSpec = motion.fastEffectsSpec(),
)

/** The same for an item of a lazy grid. */
fun LazyGridItemScope.movingItem(motion: MotionScheme): Modifier = Modifier.animateItem(
    fadeInSpec = motion.defaultEffectsSpec(),
    placementSpec = motion.defaultSpatialSpec(),
    fadeOutSpec = motion.fastEffectsSpec(),
)
