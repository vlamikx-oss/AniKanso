// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onStart

/** Gives the pages that the test sends to [page], and records what the ViewModel asked for. */
internal class FakeMediaRepository : MediaRepository {

    val page = MutableSharedFlow<Cached<MediaPage>>(replay = 1)

    /** One for each time [page] was collected: of which title, and whether that was a refresh. */
    val loads = mutableListOf<Pair<Int, Boolean>>()

    override fun page(mediaId: Int, refresh: Boolean): Flow<Cached<MediaPage>> =
        page.onStart { loads += mediaId to refresh }
}
