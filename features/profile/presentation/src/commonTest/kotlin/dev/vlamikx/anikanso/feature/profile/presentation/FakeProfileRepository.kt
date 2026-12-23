// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.feature.profile.domain.ProfileRepository
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart

/** Gives the states that the test sends to [stats], and records what the ViewModel asked for. */
internal class FakeProfileRepository(viewer: ProfileViewer? = null, stored: Stats? = null) : ProfileRepository {

    val viewer = MutableStateFlow(viewer)
    val stats = MutableSharedFlow<Cached<Stats>>(replay = 1)
    val stored = MutableStateFlow(stored)

    /** One for each time [stats] was collected: whether that was a refresh. */
    val loads = mutableListOf<Boolean>()

    override fun viewer(): Flow<ProfileViewer?> = viewer

    override fun stats(refresh: Boolean): Flow<Cached<Stats>> = stats.onStart { loads += refresh }

    override fun storedStats(): Flow<Stats?> = stored
}
