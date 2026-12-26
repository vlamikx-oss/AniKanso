// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.common.Cached
import kotlinx.coroutines.flow.Flow

/** The pages of anime and manga. The data Layer implements it. */
interface MediaRepository {

    /**
     * The page of the media [mediaId], now and each time it changes on the device. A collection is a visit: it asks AniList
     * again when what the device has is a day old or missing, and with [refresh] in any case. A page that AniList doesn't
     * have fails with `AppError.NotFound`.
     */
    fun page(mediaId: Int, refresh: Boolean = false): Flow<Cached<MediaPage>>
}
