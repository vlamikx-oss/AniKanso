// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The Viewer whose data is on this device, which outlives their token. */
internal fun interface StoredViewer {

    /** The Viewer's id, or null when nobody's data is here. */
    suspend fun id(): Int?
}

/** Takes the id from the session file, because the database keeps no Viewer yet. */
@ContributesBinding(AppScope::class)
@Inject
internal class SessionFileViewer(private val login: SavedLogin) : StoredViewer {

    override suspend fun id(): Int? = login.viewerId().getOrNull()
}
