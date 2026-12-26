// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.flow.Flow

/** The pages of anime and manga. The data Layer implements it. */
interface MediaRepository {

    /**
     * The page of the media [mediaId], now and each time it changes on the device. A collection is a visit: it asks AniList
     * again when what the device has is a day old or missing, and with [refresh] in any case. A page that AniList doesn't
     * have fails with `AppError.NotFound`.
     */
    fun page(mediaId: Int, refresh: Boolean = false): Flow<Cached<MediaPage>>

    /**
     * What the page of the media [mediaId] shows further down, with voice actors who speak [voiceActors], now and each
     * time it changes on the device. A collection asks AniList for all of it, in one request, when any of it is missing or a
     * week old, and with [refresh] in any case.
     */
    fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, refresh: Boolean = false): Flow<Cached<MediaSections>>
}
