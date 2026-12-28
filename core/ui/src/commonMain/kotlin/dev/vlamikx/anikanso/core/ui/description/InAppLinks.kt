// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.description

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Opens the screen that a link in a [DescriptionText] leads to, or returns false when the app has none for its address.
 * The Composition root provides it, as it alone knows every screen. Without it, as in a preview, no link has one.
 */
val LocalInAppLinks = staticCompositionLocalOf<(url: String) -> Boolean> { { false } }
