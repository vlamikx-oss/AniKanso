// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed_offline
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** How a snackbar says that a refresh failed, while what was there before still shows. */
val LoadFailure.refreshMessage: StringResource
    get() = when (this) {
        LoadFailure.Offline -> Res.string.refresh_failed_offline
        LoadFailure.NotAnswering -> Res.string.refresh_failed_not_answering
        LoadFailure.Other -> Res.string.refresh_failed
    }

/** Says that a refresh failed, and gives whether the user wants to try again. */
suspend fun SnackbarHostState.offerRetry(failure: LoadFailure): Boolean =
    offer(getString(failure.refreshMessage), getString(Res.string.retry))

/** Shows [message] in place of an older one, and gives whether the user picked [action]. */
suspend fun SnackbarHostState.offer(message: String, action: String): Boolean {
    currentSnackbarData?.dismiss()
    return showSnackbar(message, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed
}
