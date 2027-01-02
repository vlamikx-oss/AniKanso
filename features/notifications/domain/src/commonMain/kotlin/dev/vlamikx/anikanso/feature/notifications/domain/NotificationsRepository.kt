// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlin.time.Instant

/** What the device keeps of the Viewer for their notifications. */
interface NotificationsRepository {

    /** Every episode that aired up to then was posted, or never will be. Null until the first run after a login. */
    suspend fun postedThrough(): Instant?

    /** Moves [postedThrough] to [time]. It does nothing for a Guest. */
    suspend fun setPostedThrough(time: Instant)

    /** The language of the titles, as the Viewer chose it, or null for a Guest. */
    suspend fun titleLanguage(): TitleLanguage?
}
