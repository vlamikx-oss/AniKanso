// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable

/**
 * Opens nothing. AniList's page shows the desktop's token to copy, and the app has no field to paste it into yet, so
 * nobody is sent to approve a login that can't finish.
 */
@Composable
internal actual fun rememberLoginPageOpener(): (url: String) -> Boolean = { false }
