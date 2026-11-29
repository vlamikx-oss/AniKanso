// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/**
 * Adds a Feature's screens to the app. Each Presentation layer contributes one into the dependency graph's set, and
 * the Composition root runs them all.
 *
 * ```
 * override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
 *     entry<CharactersKey> { CharactersScreen() }
 * }
 * ```
 */
fun interface EntryInstaller {
    fun EntryProviderScope<NavKey>.install(navigator: Navigator)
}
