// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable

/**
 * Reports that the app has started, once the first frame after [predicate] became true is drawn. Home calls it, as the
 * screen the app opens on (ADR-0077). Android logs the time as "Fully drawn"; the desktop shell measures it.
 */
@Composable
expect fun ReportDrawnWhen(predicate: () -> Boolean)
