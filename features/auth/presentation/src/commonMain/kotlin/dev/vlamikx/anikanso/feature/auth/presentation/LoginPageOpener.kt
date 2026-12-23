// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable

/** Opens AniList's page, whose URL it is given, on top of the app. Returns false when nothing could open it. */
@Composable
internal expect fun rememberLoginPageOpener(): (url: String) -> Boolean
