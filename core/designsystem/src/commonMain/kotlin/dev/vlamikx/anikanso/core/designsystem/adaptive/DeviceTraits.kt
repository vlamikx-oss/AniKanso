// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/**
 * What the device offers for input and how it is held, so a screen can adapt beyond window size: bigger targets for a
 * finger, hover and shortcuts for a mouse and keyboard, a split layout for a half-folded foldable.
 *
 * Window size decides the layout first ([currentNavigationLayout] and the list-detail scene). These traits refine it.
 */
@Immutable
data class DeviceTraits(val pointer: PointerPrecision, val keyboard: KeyboardKind, val posture: Posture)

/** The most precise pointer the device has. */
enum class PointerPrecision {
    /** A mouse, trackpad or stylus: small targets and hover work. */
    Fine,

    /** A finger, or anything as imprecise: targets need to be at least 48 dp. */
    Coarse,

    /** No pointer at all, such as a TV with only a D-pad: everything has to be reachable by focus. */
    None,
}

/** The keyboard the user types on. */
enum class KeyboardKind {
    /** A hardware keyboard: keyboard shortcuts are worth offering. */
    Physical,

    /** An on-screen keyboard, which covers part of the window when it opens. */
    Virtual,

    /** No keyboard. */
    None,
}

/** How the device is held. Only a foldable is ever anything but [Flat]. */
enum class Posture {
    Flat,

    /** Half-folded with the hinge horizontal, like a laptop: content on top, controls below. */
    Tabletop,

    /** Half-folded with the hinge vertical, like a book: one pane on each side. */
    Book,
}

/**
 * The current [DeviceTraits]. They change while the app runs, such as when a keyboard is plugged in or a foldable is
 * half-folded.
 *
 * Android reads them from Compose's experimental `mediaQuery`. Desktop reports a fine pointer and a physical
 * keyboard, because Compose Multiplatform has no desktop implementation of `mediaQuery` (ADR-0014).
 */
@Composable
expect fun rememberDeviceTraits(): DeviceTraits
