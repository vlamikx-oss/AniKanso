// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed_offline
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed_not_answering
import dev.vlamikx.anikanso.core.resources.generated.resources.sync_failed_offline
import kotlinx.coroutines.Job
import kotlinx.coroutines.job

/** Says that a refresh failed for [failure], while what was there before still shows. It goes with its [viewModel]. */
fun refreshFailedMessage(failure: LoadFailure, viewModel: ViewModel, onRetry: () -> Unit): AppMessage =
    refreshFailedMessage(failure, viewModel.job, onRetry)

/** The same for less than a screen: it goes when [owner] ends, such as a list that another one took the place of. */
fun refreshFailedMessage(failure: LoadFailure, owner: Job?, onRetry: () -> Unit): AppMessage = AppMessage(
    text = MessageText.Plain(
        when (failure) {
            LoadFailure.Offline -> Res.string.refresh_failed_offline
            LoadFailure.NotAnswering -> Res.string.refresh_failed_not_answering
            LoadFailure.Other -> Res.string.refresh_failed
        },
    ),
    action = MessageAction(Res.string.retry, onRetry),
    owner = owner,
    replacesSameText = true,
)

/** Says that the Sync that a person asked for failed for [failure]. */
fun syncFailedMessage(failure: LoadFailure, onRetry: () -> Unit) = AppMessage(
    text = MessageText.Plain(
        when (failure) {
            LoadFailure.Offline -> Res.string.sync_failed_offline
            LoadFailure.NotAnswering -> Res.string.sync_failed_not_answering
            LoadFailure.Other -> Res.string.sync_failed
        },
    ),
    action = MessageAction(Res.string.retry, onRetry),
    replacesSameText = true,
)

/** Ends when the screen of this ViewModel leaves its back stack. For [AppMessage.owner]. */
val ViewModel.job: Job get() = viewModelScope.coroutineContext.job
