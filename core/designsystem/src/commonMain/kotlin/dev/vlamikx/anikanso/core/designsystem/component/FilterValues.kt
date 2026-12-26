// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.filter_excluded
import dev.vlamikx.anikanso.core.designsystem.generated.resources.filter_values_joined
import org.jetbrains.compose.resources.stringResource

/** The value of a [FilterLabel] that is set to all of [values], each in its [word]. Null when there is none. */
@Composable
fun <T> filterValue(values: Iterable<T>, word: @Composable (T) -> String): String? =
    values.map { word(it) }.reduceOrNull { all, next -> stringResource(Res.string.filter_values_joined, all, next) }

/** The value of a [FilterLabel] that is set to these [picks]: first what they include, and then what they exclude. */
@Composable
fun filterValue(vararg picks: Picks): String? {
    val excluded = picks.flatMap { it.excluded }.map { stringResource(Res.string.filter_excluded, it) }
    return filterValue(picks.flatMap { it.included } + excluded) { it }
}
