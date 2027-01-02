// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalFoundationStyleApi::class)

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.style.ExperimentalFoundationStyleApi
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.animate
import androidx.compose.foundation.style.focused
import androidx.compose.foundation.style.hovered
import androidx.compose.foundation.style.pressed
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import dev.vlamikx.anikanso.core.designsystem.theme.StateLayer
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A clickable area, such as a list row, that shows Material's state layers: a tint while hovered by a mouse, focused
 * by a keyboard or pressed, plus the ripple of a touch. Put the row's content in [content] with a transparent
 * background, so the tint shows through.
 *
 * When [contextMenu] has items, they open in a menu on a right click, a long press, Shift+F10 or the Menu key, and a
 * screen reader offers each of them as an action of the area. A finger's long press on something in [content] that
 * has a [Tooltip] shows that tooltip instead of the menu.
 *
 * With [longPress], a long press does that at once instead of opening the menu. Have it in [contextMenu] too, for the
 * mouse and the keyboard.
 *
 * The tint and the ripple have the [shape], which cuts off nothing of the content.
 *
 * An area that does nothing of its own has a null [onClick]: a click then opens the menu too, and
 * without a menu the area is disabled.
 */
@Composable
fun ClickableSurface(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val styleState = rememberUpdatedStyleState(interactionSource) { it.isEnabled = enabled }
    val style = stateLayerStyle(MaterialTheme.colorScheme.onSurface, shape)
    // Where the menu opens, counted from the top start corner of the area, so from the right in a right-to-left
    // layout. Null while it is closed.
    var menuPosition by remember { mutableStateOf<Offset?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val layoutDirection by rememberUpdatedState(LocalLayoutDirection.current)
    // The keyboard and a long press have no point to open at, so the menu opens below the area, at its start.
    val openBelow = { menuPosition = Offset(0f, size.height.toFloat()) }
    val hasMenu = enabled && contextMenu.isNotEmpty()
    val longPressClaim = remember { LongPressClaim() }
    val onLongPress = { if (!longPressClaim.taken) (longPress?.onClick ?: openBelow)() }
    Box(
        modifier = modifier
            .onSizeChanged { size = it }
            .then(
                if (hasMenu) {
                    Modifier
                        .openMenuOnSecondaryClick { click ->
                            val fromStart = if (layoutDirection ==
                                LayoutDirection.Ltr
                            ) {
                                click.x
                            } else {
                                size.width - click.x
                            }
                            menuPosition = Offset(fromStart, click.y)
                        }
                        .openMenuOnMenuKey(openBelow)
                        .resetPerPress(longPressClaim)
                        .offerAsActions(contextMenu)
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                interactionSource = interactionSource,
                // `RippleOver` shows it, in the shape.
                indication = null,
                enabled = enabled && (onClick != null || hasMenu),
                onLongClickLabel = longPress?.label,
                onLongClick = onLongPress.takeIf { hasMenu },
                onClick = onClick ?: openBelow,
            )
            .styleable(styleState, style),
    ) {
        // An area without a menu leaves the claim to the one around it, if any.
        CompositionLocalProvider(
            LocalLongPressClaim provides if (hasMenu) longPressClaim else LocalLongPressClaim.current,
            content = content,
        )
        RippleOver(interactionSource, shape)
        if (hasMenu) {
            ContextMenu(
                items = contextMenu,
                position = menuPosition,
                areaSize = size,
                onDismiss = { menuPosition = null },
            )
        }
    }
}

/**
 * Material's ripple for what happens to [interactionSource], over what else is in the box and in the [shape]. As the
 * indication of a modifier it could only have a shape that cuts off the content, too.
 */
@Composable
fun BoxScope.RippleOver(interactionSource: InteractionSource, shape: Shape, modifier: Modifier = Modifier) {
    Box(modifier.matchParentSize().clip(shape).indication(interactionSource, ripple()))
}

/** One choice in the menu of a [ClickableSurface]: [label] says what [onClick] does. */
@Immutable
data class ContextMenuItem(val label: String, val onClick: () -> Unit)

@Composable
private fun ContextMenu(
    items: ImmutableList<ContextMenuItem>,
    position: Offset?,
    areaSize: IntSize,
    onDismiss: () -> Unit,
) {
    // A menu is placed below its anchor, at the anchor's start, so the offset counts from the bottom start corner.
    // `position` already counts from the start, in either layout direction.
    val offset = with(LocalDensity.current) {
        val from = position ?: Offset.Zero
        DpOffset(from.x.toDp(), (from.y - areaSize.height).toDp())
    }
    DropdownMenu(expanded = position != null, onDismissRequest = onDismiss, offset = offset) {
        ContextMenuItems(items, onPick = onDismiss)
    }
}

/** The [items] of an open menu, one below the other. [onPick] runs before what the picked one does. */
@Composable
fun ContextMenuItems(items: ImmutableList<ContextMenuItem>, modifier: Modifier = Modifier, onPick: () -> Unit = {}) {
    Column(modifier) {
        items.forEach { item ->
            DropdownMenuItem(
                text = { Text(item.label) },
                onClick = {
                    onPick()
                    item.onClick()
                },
            )
        }
    }
}

/**
 * Calls [open] with where a right click, or a two-finger click on a trackpad, pressed the element.
 *
 * It takes the click in the initial pass, before the `clickable` inside it sees it: on Android, `clickable` takes a
 * press of any mouse button as a click, so a right click would also open the row.
 */
private fun Modifier.openMenuOnSecondaryClick(open: (Offset) -> Unit): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val press = awaitPointerEvent(PointerEventPass.Initial)
            if (press.type != PointerEventType.Press || !press.buttons.isSecondaryPressed) continue
            press.changes.forEach { it.consume() }
            open(press.changes.first().position)
            // The release of the same click, which the `clickable` mustn't see either.
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}

/** Calls [open] when the element has the focus and the user presses the Menu key or Shift+F10. */
private fun Modifier.openMenuOnMenuKey(open: () -> Unit): Modifier = onKeyEvent { event ->
    val isMenuKey = event.key == Key.Menu || (event.key == Key.F10 && event.isShiftPressed)
    if (isMenuKey && event.type == KeyEventType.KeyDown) open()
    isMenuKey
}

/** Gives a screen reader each of [items] as an action of the element. */
private fun Modifier.offerAsActions(items: ImmutableList<ContextMenuItem>): Modifier = semantics {
    customActions = items.map { item ->
        CustomAccessibilityAction(item.label) {
            item.onClick()
            true
        }
    }
}

/** The [StateLayer] tints of [content] colour in the [shape], as a style. */
private fun stateLayerStyle(content: Color, shape: Shape): Style = Style {
    shape(shape)
    background(Color.Transparent)
    hovered { animate { background(content.copy(alpha = StateLayer.HOVERED_ALPHA)) } }
    focused { animate { background(content.copy(alpha = StateLayer.FOCUSED_ALPHA)) } }
    pressed { animate { background(content.copy(alpha = StateLayer.PRESSED_ALPHA)) } }
}
