// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.testing

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import kotlinx.coroutines.CompletableDeferred

/**
 * Stands in for AniList's side of the Viewer options. It records what it is [asked] for and hands what it accepts to
 * [onSaved], for a test to change its own Viewer with. While [failure] is set, such as [Offline], [Lapsed] or [Refused],
 * every change fails with it. After [hold] the changes wait for [release].
 */
class FakeViewerOptions(var failure: AppError? = null, private val onSaved: (ViewerOption) -> Unit = {}) :
    ViewerOptions {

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
        gate.await()
        failure?.let { return Result.failure(it) }
        onSaved(option)
        return Result.success(Unit)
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
