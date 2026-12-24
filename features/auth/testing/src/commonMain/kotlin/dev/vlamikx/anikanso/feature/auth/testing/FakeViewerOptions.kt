// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.testing

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import kotlinx.coroutines.CompletableDeferred

/**
 * Stands in for AniList's side of the Viewer options, and records what it is [asked] for. A change that begins while
 * [failure] is set, such as [Offline], [Lapsed] or [Refused], fails with it. After [hold] the changes wait for [release].
 */
class FakeViewerOptions(var failure: AppError? = null) : ViewerOptions {

    private val recorded = mutableListOf<ViewerOption>()
    private var gate = CompletableDeferred(Unit)

    /** Every change so far, the oldest first, whether or not it failed. */
    val asked: List<ViewerOption> get() = recorded.toList()

    fun hold() {
        gate = CompletableDeferred()
    }

    fun release() {
        gate.complete(Unit)
    }

    override suspend fun update(option: ViewerOption): Result<Unit> {
        recorded += option
        val failure = failure
        gate.await()
        return if (failure == null) Result.success(Unit) else Result.failure(failure)
    }

    companion object {
        /** There is no connection. */
        val Offline = AppError.Network()

        /** AniList no longer accepts the Viewer's token. */
        val Lapsed = AppError.TokenRefused()

        /** AniList finds something wrong with the change. */
        val Refused = AppError.Validation.Other(listOf("The score format is invalid."))
    }
}
