// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import dev.vlamikx.anikanso.core.designsystem.component.IconToggle
import dev.vlamikx.anikanso.core.designsystem.component.PillToggle
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.favourite
import dev.vlamikx.anikanso.core.resources.generated.resources.favourite_blocked
import dev.vlamikx.anikanso.core.resources.generated.resources.favourite_offline
import org.jetbrains.compose.resources.stringResource

/**
 * The heart of a page: whether what it shows is one of the Viewer's Favourites, and why that can't be changed, if it
 * can't.
 */
@Immutable
data class HeartState(val isFavourite: Boolean, val isOnline: Boolean = true, val isBlocked: Boolean = false) {

    val isEnabled: Boolean get() = isOnline && !isBlocked
}

/** The [heart] as an icon in the colour of what it is on. */
@Composable
fun HeartButton(heart: HeartState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val toggle = withTick(onClick)
    val color = LocalContentColor.current
    IconToggle(
        icon = AppIcons.Favourite,
        checked = heart.isFavourite,
        onCheckedChange = { toggle() },
        hint = heart.hint(),
        modifier = modifier,
        enabled = heart.isEnabled,
        color = color,
        checkedColor = color,
    )
}

/** The [heart] beside its short [count], which [countInWords] says, such as "23k favourites". Both are null if unknown. */
@Composable
fun HeartPill(
    heart: HeartState,
    count: String?,
    countInWords: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggle = withTick(onClick)
    PillToggle(
        icon = AppIcons.Favourite,
        value = count,
        checked = heart.isFavourite,
        onCheckedChange = { toggle() },
        hint = listOfNotNull(heart.hint(), countInWords).joinToString(SEPARATOR),
        modifier = modifier,
        enabled = heart.isEnabled,
    )
}

@Composable
private fun HeartState.hint(): String = stringResource(
    when {
        isBlocked -> Res.string.favourite_blocked
        !isOnline -> Res.string.favourite_offline
        else -> Res.string.favourite
    },
)

/** [onClick] with a tick to feel, as every change of the Viewer's has. */
@Composable
@ReadOnlyComposable
private fun withTick(onClick: () -> Unit): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
        onClick()
    }
}

private const val SEPARATOR = "\u00A0· "
