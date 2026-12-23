// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.common.Cached
import kotlinx.coroutines.flow.Flow

/** The Viewer and their Stats, kept on the device. */
interface ProfileRepository {

    /** Who the Viewer is, or null while nobody's data is on the device. A Sync keeps it up to date. */
    fun viewer(): Flow<ProfileViewer?>

    /**
     * The Viewer's Stats. What is stored shows at once, and a collection fetches them when nothing is, when they are
     * old, or with [refresh], for someone who asked for it. Collect again to check again. A failure is an `AppError`.
     *
     * It is loading until there is a Viewer. This needs their token: while the Session is lapsed, use [storedStats].
     */
    fun stats(refresh: Boolean = false): Flow<Cached<Stats>>

    /** The Viewer's Stats as they were last fetched, or null when they never were. It fetches nothing. */
    fun storedStats(): Flow<Stats?>
}
