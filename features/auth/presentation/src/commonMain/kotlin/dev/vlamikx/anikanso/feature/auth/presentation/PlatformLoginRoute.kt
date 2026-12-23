// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable

/**
 * The login of this platform (ADR-0069). On Android, AniList's page sends its answer back to the app. The desktop has
 * nothing to take one, so there the user copies the token. [onClose] leaves the screen.
 */
@Composable
internal expect fun PlatformLoginRoute(onClose: () -> Unit)
