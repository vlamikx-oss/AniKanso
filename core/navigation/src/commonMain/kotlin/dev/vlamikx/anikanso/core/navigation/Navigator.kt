// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.savedstate.serialization.SavedStateConfiguration

/**
 * Moves between screens. Each of the [destinations], the screens the navigation bar or rail leads to, has a back stack
 * of its own in [backStacks], which starts with it and stays while another destination is shown. The first destination
 * is where the app opens, and where back leads from the others. Create one with [rememberNavigator].
 */
@Stable
class Navigator internal constructor(
    internal val destinations: List<NavKey>,
    internal val backStacks: List<NavBackStack<NavKey>>,
    current: MutableIntState,
    private val picks: List<MutableIntState> = destinations.map { mutableIntStateOf(0) },
) {
    internal var current by current
        private set

    private val backStack: NavBackStack<NavKey> get() = backStacks[current]

    /** The destination whose back stack is shown. */
    val destination: NavKey get() = destinations[current]

    /** Whether [back] leads anywhere. It doesn't on the first destination's own screen. */
    val canGoBack: Boolean get() = backStack.size > 1 || current != 0

    /** Opens [key] on top of the current screen. */
    fun navigate(key: NavKey) {
        backStack.add(key)
    }

    /**
     * Opens [key] in place of the current screen when [replaces] is true for that screen, and on top of it otherwise.
     *
     * A list-detail flow uses it so that picking item after item in two panes doesn't stack up details that back would
     * then walk through one by one.
     */
    fun navigate(key: NavKey, replaces: (current: NavKey) -> Boolean) {
        if (replaces(backStack.last())) backStack[backStack.lastIndex] = key else backStack.add(key)
    }

    /**
     * Closes the current screen, or leads from a destination's own screen to the first destination. The first one's
     * own screen stays: leaving the app is the platform's job.
     */
    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else current = 0
    }

    /** Closes [key] if it is the current screen. It does nothing once the user has closed it themselves. */
    fun close(key: NavKey) {
        if (backStack.last() == key) back()
    }

    /** Shows [destination] as it was left, or its own screen when it is shown already. */
    fun switchTo(destination: NavKey) {
        val index = destinations.indexOf(destination)
        require(index >= 0) { "$destination isn't a destination of the navigation bar." }
        picks[index].intValue++
        if (index == current) closeAllAboveDestination() else current = index
    }

    /**
     * How many times [switchTo] led to [destination]. A screen that shows a new visit differently from a return from a
     * screen above it tells the two apart by this.
     */
    fun picksOf(destination: NavKey): Int = picks[destinations.indexOf(destination)].intValue

    /**
     * Opens the screen a deep link leads to on top of the current one, unless it is that one. A link to a destination
     * opens the destination's own screen instead.
     */
    fun openLink(key: NavKey) {
        if (key in destinations) {
            current = destinations.indexOf(key)
            closeAllAboveDestination()
        } else if (backStack.last() != key) {
            navigate(key)
        }
    }

    /**
     * Shows [destination] with [key] on top, from wherever the app is. If that back stack holds [key] already, the
     * screens above it are closed instead, so asking twice doesn't open it twice.
     */
    fun openWithin(destination: NavKey, key: NavKey) {
        if (destination != this.destination) switchTo(destination)
        val opened = backStack.lastIndexOf(key)
        if (opened < 0) navigate(key) else while (backStack.lastIndex > opened) backStack.removeAt(backStack.lastIndex)
    }

    /** Closes every screen above every destination's own, and shows the first destination, as at a logout. */
    fun startOver() {
        backStacks.forEach { it.closeAllAboveDestination() }
        current = 0
    }

    private fun closeAllAboveDestination() = backStack.closeAllAboveDestination()

    private fun NavBackStack<NavKey>.closeAllAboveDestination() {
        while (size > 1) removeAt(lastIndex)
    }
}

/**
 * The [Navigator] between [destinations], whose back stacks outlive the process. A new one opens on [openedLink], the
 * deep link that started the app, with the first destination below it. A restored one already holds its link.
 */
@Composable
fun rememberNavigator(
    destinations: List<NavKey>,
    configuration: SavedStateConfiguration,
    openedLink: NavKey? = null,
): Navigator {
    // The initial values only count for a new navigator: a restored one has its own.
    val current = rememberSaveable { mutableIntStateOf(destinations.indexOf(openedLink).coerceAtLeast(0)) }
    val linkAboveFirst = openedLink?.takeIf { it !in destinations }
    val backStacks = destinations.mapIndexed { index, destination ->
        val keys = listOfNotNull(destination, linkAboveFirst.takeIf { index == 0 })
        @Suppress("SpreadOperator") // The API takes varargs; the copy is a key or two, once.
        key(destination) { rememberNavBackStack(configuration, *keys.toTypedArray()) }
    }
    val picks = destinations.map { key(it) { rememberSaveable { mutableIntStateOf(0) } } }
    return remember(current, backStacks, picks) { Navigator(destinations, backStacks, current, picks) }
}

/**
 * What `NavDisplay` shows: the entries of the current back stack, above those of the first destination, which back
 * leads to. The entries of the other back stacks keep their state meanwhile.
 *
 * [entryDecorators] makes the decorators of one back stack, and is called for each: a decorator drops the state of an
 * entry that leaves the back stack it was made for.
 */
@Composable
fun Navigator.navEntries(
    entryDecorators: @Composable () -> List<NavEntryDecorator<NavKey>>,
    entryProvider: (NavKey) -> NavEntry<NavKey>,
): List<NavEntry<NavKey>> {
    val entries = destinations.mapIndexed { index, destination ->
        key(destination) {
            rememberDecoratedNavEntries(
                backStack = backStacks[index],
                entryDecorators = entryDecorators(),
                entryProvider = { key -> entryProvider(key).ownedBy(destination, key) },
            )
        }
    }
    return if (current == 0) entries.first() else entries.first() + entries[current]
}

/** This entry with a content key of its own per [destination]: the same screen may be open in two back stacks. */
private fun NavEntry<NavKey>.ownedBy(destination: NavKey, key: NavKey): NavEntry<NavKey> =
    NavEntry(key = key, contentKey = "$destination/$contentKey", metadata = metadata) { Content() }
