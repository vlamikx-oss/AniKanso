// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalFocusManager
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.key_alt
import dev.vlamikx.anikanso.core.resources.generated.resources.key_ctrl
import dev.vlamikx.anikanso.core.resources.generated.resources.key_shift
import dev.vlamikx.anikanso.core.resources.generated.resources.navigate_back
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh
import dev.vlamikx.anikanso.core.resources.generated.resources.search
import dev.vlamikx.anikanso.core.resources.generated.resources.with_shortcut
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A key with the modifiers held with it, such as Ctrl+R. Only the modifiers named here may be held: Ctrl+Shift+R is
 * not Ctrl+R.
 */
@Immutable
data class KeyboardShortcut(
    val key: Key,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
)

/**
 * How [shortcut] is written for the user, such as "Ctrl+R", in a tooltip or a menu. The names of the modifiers are
 * translated, as they differ by language (German says "Strg"), and the key is written as it is printed on it.
 */
@Composable
fun shortcutLabel(shortcut: KeyboardShortcut): String = buildList {
    if (shortcut.ctrl) add(stringResource(Res.string.key_ctrl))
    if (shortcut.alt) add(stringResource(Res.string.key_alt))
    if (shortcut.shift) add(stringResource(Res.string.key_shift))
    add(KeySymbols.getValue(shortcut.key))
}.joinToString("+")

/** The digit keys, which open the top-level destinations, in order. */
internal val DigitKeys =
    listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

/**
 * What is printed on each key that [AppShortcuts] uses. A shortcut on a key missing here can't be labelled, which
 * `KeyboardShortcutsTest` catches for every shortcut in [AppShortcuts].
 */
private val KeySymbols: Map<Key, String> =
    DigitKeys.mapIndexed { index, key -> key to "${index + 1}" }.toMap() +
        mapOf(Key.R to "R", Key.F to "F", Key.Comma to ",", Key.DirectionLeft to "←")

/**
 * Every keyboard shortcut of the app, defined once here. The key handling, the tooltips that name a shortcut and the
 * desktop menu bar all take them from here, so they can't disagree (ADR-0050).
 *
 * Ctrl is the main modifier, as on Android and Linux. Escape is left to close a menu or dialog, so back is Alt+Left,
 * as in a browser.
 */
object AppShortcuts {

    /** Leave the current screen, such as closing a character's detail. */
    val Back = KeyboardShortcut(Key.DirectionLeft, alt = true)

    /** Load the current screen's content again. */
    val Refresh = KeyboardShortcut(Key.R, ctrl = true)

    /** Search what the current screen shows. */
    val Search = KeyboardShortcut(Key.F, ctrl = true)

    /** Open the settings, from any screen. */
    val Settings = KeyboardShortcut(Key.Comma, ctrl = true)

    /** Ctrl+1 to Ctrl+9 open the top-level destinations, in the order the navigation bar or rail shows them. */
    fun destination(index: Int): KeyboardShortcut? =
        DigitKeys.getOrNull(index)?.let { KeyboardShortcut(it, ctrl = true) }

    /**
     * The shortcuts that screens add with [KeyboardShortcutAction], with the name of what each does, in the order a
     * list of the app's shortcuts shows them. A new one goes here too, so the lists can't miss it.
     */
    val ScreenShortcuts: Map<KeyboardShortcut, StringResource> = mapOf(
        Back to Res.string.navigate_back,
        Refresh to Res.string.refresh,
        Search to Res.string.search,
    )
}

/** A control's [label] followed by its [shortcut], such as "Back (Alt+←)", for a tooltip. */
@Composable
fun withShortcut(label: String, shortcut: KeyboardShortcut): String =
    stringResource(Res.string.with_shortcut, label, shortcutLabel(shortcut))

/**
 * The outermost element of the app, which runs the app-wide shortcuts in [actions], and the shortcuts that the screens
 * inside [content] add with [KeyboardShortcutAction]. [state] tells whoever holds it what each shortcut runs, such as
 * the desktop menu bar, which runs the same actions from its items.
 *
 * A key reaches only the elements around the focused one, so this element takes the focus whenever nothing inside it
 * has it. The shortcuts then work as soon as the app opens, before the user has moved the focus anywhere, and Tab
 * moves the focus into [content]. A focused element sees a key first, so a text field keeps its own keys. Holding a
 * shortcut down runs its action once, not once per key repeat.
 *
 * The arrow keys move the focus to the nearest element in their direction, such as the next row of a list, unless the
 * focused element uses them itself. Android does that by itself and desktop doesn't, so this does it for both.
 */
@Composable
fun KeyboardShortcutRoot(
    actions: Map<KeyboardShortcut, () -> Unit>,
    modifier: Modifier = Modifier,
    state: KeyboardShortcutState = remember { KeyboardShortcutState() },
    content: @Composable () -> Unit,
) {
    SideEffect { state.appActions = actions }
    val focusRequester = remember { FocusRequester() }
    @Suppress("UnnecessaryLaunchedEffect") // Takes the focus once; a SideEffect would take it on every recomposition.
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    val actionFor = remember(state) { state::actionFor }
    Box(
        modifier = modifier
            .focusRequester(focusRequester)
            // Takes the focus back when the focused element leaves the screen, such as a row scrolled far away.
            .onFocusChanged { if (!it.hasFocus) focusRequester.requestFocus() }
            .then(KeyboardShortcutsElement(actionFor))
            .focusTarget(),
    ) {
        CompositionLocalProvider(LocalScreenShortcutActions provides state.screenActions, content = content)
    }
}

/**
 * What each shortcut of a [KeyboardShortcutRoot] runs: the app-wide actions it was given, and the actions that the
 * screens shown inside it added. It is read in snapshots, so a composable that reads [actionFor] follows the screens
 * as they come and go.
 */
@Stable
class KeyboardShortcutState {
    internal val screenActions = ScreenShortcutActions()

    internal var appActions: Map<KeyboardShortcut, () -> Unit> by mutableStateOf(emptyMap())

    /**
     * What pressing [shortcut] runs now, or null when it runs nothing, such as Back while no screen can go back. The
     * screens' shortcuts come first, so a screen can take over an app-wide one while it is shown.
     */
    fun actionFor(shortcut: KeyboardShortcut): (() -> Unit)? = screenActions.actionFor(shortcut) ?: appActions[shortcut]
}

/**
 * Runs [action] when the user presses [shortcut], for as long as the calling screen is shown inside a
 * [KeyboardShortcutRoot], wherever the focus is. When two screens shown at once add the same shortcut, the one added
 * last gets it, and the other gets it back when that one leaves.
 */
@Composable
fun KeyboardShortcutAction(shortcut: KeyboardShortcut, action: () -> Unit) {
    val screenActions = LocalScreenShortcutActions.current ?: return
    val currentAction = rememberUpdatedState(action)
    DisposableEffect(screenActions, shortcut) {
        val added = screenActions.add(shortcut, currentAction)
        onDispose { screenActions.remove(added) }
    }
}

private val LocalScreenShortcutActions = staticCompositionLocalOf<ScreenShortcutActions?> { null }

/** The shortcuts the shown screens added, oldest first. */
internal class ScreenShortcutActions {
    /** One shortcut a screen added. Removing it takes back that addition and no other. */
    class Added(val shortcut: KeyboardShortcut, val action: State<() -> Unit>)

    private val added = mutableStateListOf<Added>()

    fun add(shortcut: KeyboardShortcut, action: State<() -> Unit>): Added = Added(shortcut, action).also { added += it }

    fun remove(addition: Added) {
        added.remove(addition)
    }

    fun actionFor(shortcut: KeyboardShortcut): (() -> Unit)? =
        added.lastOrNull { it.shortcut == shortcut }?.action?.value
}

/** Runs the action that [actionFor] gives for a pressed shortcut. A shortcut without one goes on to the parent. */
private class KeyboardShortcutsElement(private val actionFor: (KeyboardShortcut) -> (() -> Unit)?) :
    ModifierNodeElement<KeyboardShortcutsNode>() {
    override fun create() = KeyboardShortcutsNode(actionFor)

    override fun update(node: KeyboardShortcutsNode) {
        node.actionFor = actionFor
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "keyboardShortcuts"
    }

    override fun equals(other: Any?) = other is KeyboardShortcutsElement && other.actionFor === actionFor

    override fun hashCode() = actionFor.hashCode()
}

private class KeyboardShortcutsNode(var actionFor: (KeyboardShortcut) -> (() -> Unit)?) :
    Modifier.Node(),
    KeyInputModifierNode,
    CompositionLocalConsumerModifierNode {

    /** The keys of shortcuts that are down. A press of one of them again is the key repeating. */
    private val keysDown = mutableSetOf<Key>()

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp) {
            return keysDown.remove(event.key)
        }
        // Only the key held last repeats, so a press of another key means the user let go of the ones held before.
        // Their releases may never have arrived, such as when the window lost the focus while they were down.
        if (event.type == KeyEventType.KeyDown && event.key !in keysDown) keysDown.clear()
        val shortcut = event.toShortcut() ?: return false
        FocusDirections[shortcut]?.let { direction -> return currentValueOf(LocalFocusManager).moveFocus(direction) }
        val action = actionFor(shortcut) ?: return false
        if (keysDown.add(event.key)) action()
        return true
    }

    override fun onPreKeyEvent(event: KeyEvent): Boolean = false
}

/** The arrow keys, pressed alone, and where each moves the focus. */
private val FocusDirections: Map<KeyboardShortcut, FocusDirection> = mapOf(
    KeyboardShortcut(Key.DirectionUp) to FocusDirection.Up,
    KeyboardShortcut(Key.DirectionDown) to FocusDirection.Down,
    KeyboardShortcut(Key.DirectionLeft) to FocusDirection.Left,
    KeyboardShortcut(Key.DirectionRight) to FocusDirection.Right,
)

/** The shortcut that this key event presses, or null when it releases a key. */
private fun KeyEvent.toShortcut(): KeyboardShortcut? = if (type != KeyEventType.KeyDown || isMetaPressed) {
    null
} else {
    KeyboardShortcut(shortcutKey(), ctrl = isCtrlPressed, shift = isShiftPressed, alt = isAltPressed)
}

/**
 * The key a shortcut means by this event: the key at the event's place on the keyboard where the keyboard layout
 * would name it otherwise, such as the digits of the number row.
 */
internal expect fun KeyEvent.shortcutKey(): Key
