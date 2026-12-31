// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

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

/** The same for what needs a [value] to show: it goes with the last one that there was, once there is none. */
@Composable
fun <T : Any> ColumnScope.Appearing(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val last = remember { LastValue<T>() }
    if (value != null) last.value = value
    Appearing(visible = value != null, modifier) { last.value?.let { content(it) } }
}

/** The same in a row, for what needs a [value] to show. */
@Composable
fun <T : Any> RowScope.Appearing(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val last = remember { LastValue<T>() }
    if (value != null) last.value = value
    Appearing(visible = value != null, modifier) { last.value?.let { content(it) } }
}

private class LastValue<T> {
    var value: T? = null
}

/**
 * Fades from one [content] to another in the same place, such as from a placeholder to what has loaded, once the
 * [contentKey] of [state] changes: another type of state, unless you say otherwise. What only changes within one content
 * is not animated. The size changes at once: a page would otherwise be cut off while it grows, and lose its place.
 *
 * The key is a text because what [content] saves, such as where its list was scrolled to, is kept under the key's hash.
 * That of a text is the same after Android ended the app, and that of a class or an enum isn't.
 */
@Composable
fun <T : Any> Swapping(
    state: T,
    modifier: Modifier = Modifier,
    contentKey: (T) -> String = { it::class.toString() },
    content: @Composable (T) -> Unit,
) {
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

/**
 * The [text] of a [count] that the user changes, such as the episodes watched: as it goes up, the new one rises into the
 * place of the old one, and as it goes down, the new one sinks into it. Until it first changes it costs nothing, so a
 * long list can have one in each row.
 */
@Composable
fun Counting(count: Int, modifier: Modifier = Modifier, text: @Composable (Int) -> String) {
    val shown = remember { MutableTransitionState(count) }
    var moves by remember { mutableStateOf(false) }
    if (shown.targetState != count) {
        shown.targetState = count
        moves = true
    }
    if (!moves) {
        Text(text(count), modifier)
        return
    }
    val motion = MaterialTheme.motionScheme
    rememberTransition(shown).AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            val way = if (targetState > initialState) 1 else -1
            val enter = fadeIn(motion.defaultEffectsSpec()) +
                slideInVertically(motion.defaultSpatialSpec()) { height -> way * height / 2 }
            val exit = fadeOut(motion.fastEffectsSpec()) +
                slideOutVertically(motion.defaultSpatialSpec()) { height -> -way * height / 2 }
            enter togetherWith exit using null
        },
    ) { Text(text(it)) }
}

/** For what unfolds more of itself in place, such as a card: it grows and shrinks instead of jumping. */
fun Modifier.unfolding(motion: MotionScheme): Modifier = animateContentSize(motion.defaultSpatialSpec())

/**
 * For an item of a lazy list with keys: it fades in and out, and slides to its new place. One that [fadesIn] shows what
 * is behind the list for a moment. Where items share a ground of their own, let it not: the items after it uncover it as
 * they slide away.
 */
fun LazyItemScope.movingItem(motion: MotionScheme, fadesIn: Boolean = true): Modifier = Modifier.animateItem(
    fadeInSpec = if (fadesIn) motion.defaultEffectsSpec() else null,
    placementSpec = motion.defaultSpatialSpec(),
    fadeOutSpec = motion.fastEffectsSpec(),
)

/** The same for an item of a lazy grid. */
fun LazyGridItemScope.movingItem(motion: MotionScheme): Modifier = Modifier.animateItem(
    fadeInSpec = motion.defaultEffectsSpec(),
    placementSpec = motion.defaultSpatialSpec(),
    fadeOutSpec = motion.fastEffectsSpec(),
)

/** Shrinks what it is on for a moment and lets it spring back, each time [on] changes, such as a heart that was tapped. */
@Composable
internal fun Modifier.popping(on: Boolean): Modifier {
    val scale = remember { Animatable(1f) }
    // Without a bounce, which the way back has.
    val shrink = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spring = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var last by remember { mutableStateOf(on) }
    LaunchedEffect(on) {
        if (on != last) {
            last = on
            scale.animateTo(POPPED, shrink)
            scale.animateTo(1f, spring)
        }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

private const val POPPED = 0.6f
