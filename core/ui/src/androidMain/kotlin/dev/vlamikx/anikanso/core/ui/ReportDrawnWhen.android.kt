// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.activity.compose.ReportDrawnWhen as ReportActivityDrawnWhen

@Composable
actual fun ReportDrawnWhen(predicate: () -> Boolean) = ReportActivityDrawnWhen(predicate)
